package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.wholesale.dto.PageResponse;
import com.catalogstudio.wholesale.crypto.StoreVaultService;
import com.catalogstudio.wholesale.entity.WholesaleParty;
import com.catalogstudio.wholesale.entity.WholesalePartyEntry;
import com.catalogstudio.wholesale.entity.WholesalePartyEntry.EntryType;
import com.catalogstudio.wholesale.entity.WholesalePartyPendingPost;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.repository.WholesalePartyEntryRepository;
import com.catalogstudio.wholesale.repository.WholesalePartyPendingPostRepository;
import com.catalogstudio.wholesale.repository.WholesalePartyRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Supplier-side Party / Customer Directory and Credit Khata (Udhaar Ledger).
 * Positive balance = party owes supplier (receivable).
 */
@Service
@RequiredArgsConstructor
public class WholesalePartyKhataService {

    private final WholesalePartyRepository partyRepository;
    private final WholesalePartyEntryRepository entryRepository;
    private final WholesalePartyPendingPostRepository pendingPostRepository;
    private final WholesaleStoreRepository storeRepository;
    private final WholesaleAccessService accessService;
    private final StoreWorkspaceService workspaceService;
    private final StoreVaultService vaultService;

    @Transactional(readOnly = true)
    public List<PartyRow> listParties(Long supplierUserId) {
        WholesaleStore store = requireStore(supplierUserId);
        return partyRepository.findByStoreIdOrderByNameAsc(store.getId()).stream()
                .map(WholesalePartyKhataService::toRow)
                .toList();
    }

    @Transactional
    public PartyRow createParty(Long supplierUserId, CreatePartyRequest req) {
        WholesaleStore store = requireWritableStore(supplierUserId);
        requireKhataUnlocked(store.getId());
        BigDecimal opening = money(req.openingBalance());
        WholesaleParty party = partyRepository.save(WholesaleParty.builder()
                .storeId(store.getId())
                .name(req.name().trim())
                .phone(trimToNull(req.phone()))
                .email(trimToNull(req.email()))
                .gstin(normalizeGstinOrNull(req.gstin()))
                .address(trimToNull(req.address()))
                .openingBalance(opening)
                .currentBalance(opening)
                .build());
        if (opening.compareTo(BigDecimal.ZERO) > 0) {
            entryRepository.save(WholesalePartyEntry.builder()
                    .storeId(store.getId())
                    .partyId(party.getId())
                    .entryType(EntryType.OPENING)
                    .amount(opening)
                    .balanceAfter(opening)
                    .note("Opening balance")
                    .actorUserId(supplierUserId)
                    .build());
        }
        return toRow(party);
    }

    @Transactional
    public EntryRow recordEntry(Long supplierUserId, UUID partyUuid, RecordEntryRequest req) {
        WholesaleStore store = requireWritableStore(supplierUserId);
        WholesaleParty party = partyRepository.findByUuidAndStoreId(partyUuid, store.getId())
                .orElseThrow(() -> ApiException.notFound("Party not found"));
        requireKhataUnlocked(store.getId());

        EntryType type;
        try {
            type = EntryType.valueOf(req.entryType().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("entryType must be DEBIT_BILL, CREDIT_PAYMENT, or CREDIT_NOTE");
        }
        if (type == EntryType.OPENING) {
            throw ApiException.badRequest("OPENING entry is only set when creating a party");
        }

        BigDecimal amt = money(req.amount());
        if (amt.compareTo(BigDecimal.ZERO) <= 0) {
            throw ApiException.badRequest("Amount must be greater than 0");
        }

        BigDecimal current = party.getCurrentBalance() == null ? BigDecimal.ZERO : party.getCurrentBalance();
        BigDecimal next = (type == EntryType.DEBIT_BILL) ? current.add(amt) : current.subtract(amt);
        next = next.setScale(2, RoundingMode.HALF_UP);

        party.setCurrentBalance(next);
        partyRepository.save(party);

        WholesalePartyEntry saved = entryRepository.save(WholesalePartyEntry.builder()
                .storeId(store.getId())
                .partyId(party.getId())
                .entryType(type)
                .amount(amt)
                .balanceAfter(next)
                .paymentMode(trimToNull(req.paymentMode()))
                .referenceId(trimToNull(req.referenceId()))
                .note(trimToNull(req.note()))
                .actorUserId(supplierUserId)
                .build());

        return toEntryRow(saved);
    }

    @Transactional
    public void queueLockedCreditBill(Long supplierUserId, UUID partyUuid, BigDecimal amount, String referenceId, String note) {
        WholesaleStore store = requireWritableStore(supplierUserId);
        WholesalePartyPendingPost post = new WholesalePartyPendingPost();
        post.setStoreId(store.getId());
        post.setPartyUuid(partyUuid);
        post.setAmountEnc(com.catalogstudio.common.crypto.AesGcm.encryptToBase64(
                com.catalogstudio.common.crypto.DataKek.primaryKey(),
                money(amount).toPlainString()));
        post.setReferenceId(trimToNull(referenceId));
        post.setNote(trimToNull(note));
        post.setActorUserId(supplierUserId);
        pendingPostRepository.save(post);
    }

    @Transactional(readOnly = true)
    public PageResponse<EntryRow> listEntries(Long supplierUserId, UUID partyUuid, int page, int size) {
        WholesaleStore store = requireStore(supplierUserId);
        WholesaleParty party = partyRepository.findByUuidAndStoreId(partyUuid, store.getId())
                .orElseThrow(() -> ApiException.notFound("Party not found"));
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        Page<WholesalePartyEntry> result = entryRepository.findByStoreIdAndPartyIdOrderByCreatedAtDesc(
                store.getId(), party.getId(), pageable);
        List<EntryRow> rows = result.getContent().stream().map(WholesalePartyKhataService::toEntryRow).toList();
        return PageResponse.of(result, rows);
    }

    private void requireKhataUnlocked(Long storeId) {
        if (vaultService.sealingEnabled(storeId) && !vaultService.unlocked(storeId)) {
            throw StoreVaultService.locked();
        }
    }

    private WholesaleStore requireStore(Long supplierUserId) {
        return workspaceService.requireVisibleStore(supplierUserId, StorePermission.KHATA_MANAGE);
    }

    private WholesaleStore requireWritableStore(Long supplierUserId) {
        return workspaceService.requireWritableStore(supplierUserId, StorePermission.KHATA_MANAGE);
    }

    private static BigDecimal money(BigDecimal v) {
        return v == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : v.setScale(2, RoundingMode.HALF_UP);
    }

    private static String trimToNull(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }

    private static String normalizeGstinOrNull(String s) {
        return StringUtils.hasText(s) ? s.trim().toUpperCase(Locale.ROOT) : null;
    }

    private static PartyRow toRow(WholesaleParty p) {
        return new PartyRow(
                p.getUuid(),
                p.getName(),
                p.getPhone(),
                p.getEmail(),
                p.getGstin(),
                p.getAddress(),
                p.getOpeningBalance(),
                p.getCurrentBalance(),
                p.getCreatedAt(),
                p.getUpdatedAt());
    }

    private static EntryRow toEntryRow(WholesalePartyEntry e) {
        return new EntryRow(
                e.getUuid(),
                e.getEntryType().name(),
                e.getAmount(),
                e.getBalanceAfter(),
                e.getPaymentMode(),
                e.getReferenceId(),
                e.getNote(),
                e.getCreatedAt());
    }

    public record CreatePartyRequest(
            @NotBlank @Size(max = 160) String name,
            @Size(max = 20) String phone,
            @Size(max = 255) String email,
            @Size(max = 20) String gstin,
            @Size(max = 500) String address,
            @DecimalMin("0.00") BigDecimal openingBalance
    ) {}

    public record RecordEntryRequest(
            @NotBlank String entryType,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @Size(max = 24) String paymentMode,
            @Size(max = 80) String referenceId,
            @Size(max = 500) String note
    ) {}

    public record PartyRow(
            UUID id,
            String name,
            String phone,
            String email,
            String gstin,
            String address,
            BigDecimal openingBalance,
            BigDecimal currentBalance,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record EntryRow(
            UUID id,
            String entryType,
            BigDecimal amount,
            BigDecimal balanceAfter,
            String paymentMode,
            String referenceId,
            String note,
            Instant createdAt
    ) {}
}
