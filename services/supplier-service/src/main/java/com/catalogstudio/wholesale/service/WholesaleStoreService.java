package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.events.supplier.SupplierStoreCreatedEvent;
import com.catalogstudio.supplier.client.UserDirectoryClient;
import com.catalogstudio.supplier.client.UserSnapshot;
import com.catalogstudio.supplier.messaging.DomainEventPublisher;
import com.catalogstudio.wholesale.dto.GstLookupRequest;
import com.catalogstudio.wholesale.dto.GstLookupResponse;
import com.catalogstudio.wholesale.dto.OtpIssueResponse;
import com.catalogstudio.wholesale.dto.StoreCreateRequest;
import com.catalogstudio.wholesale.dto.StoreDeletionRequest;
import com.catalogstudio.wholesale.dto.StoreResponse;
import com.catalogstudio.wholesale.dto.StoreUpdateRequest;
import com.catalogstudio.wholesale.dto.SupplierBankOtpRequest;
import com.catalogstudio.wholesale.entity.WholesaleCategory;
import com.catalogstudio.wholesale.entity.WholesaleOtpChallenge;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.entity.WholesaleStoreCategory;
import com.catalogstudio.wholesale.repository.WholesaleCategoryRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreCategoryRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import com.catalogstudio.wholesale.service.GstVerificationService.GstLookupNames;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class WholesaleStoreService {

    private final WholesaleAccessService accessService;
    private final StoreWorkspaceService workspaceService;
    private final WholesaleStoreTeamService teamService;
    private final GstVerificationService gstVerificationService;
    private final GstMultiStoreAllowService gstMultiStoreAllowService;
    private final WholesaleStoreRepository storeRepository;
    private final WholesaleCategoryRepository categoryRepository;
    private final WholesaleStoreCategoryRepository storeCategoryRepository;
    private final WholesaleMapper mapper;
    private final DomainEventPublisher domainEventPublisher;
    private final WholesaleOtpService otpService;
    private final UserDirectoryClient userDirectoryClient;

    @Value("${catalogstudio.wholesale.store-deletion-grace-days:3}")
    private int deletionGraceDays;

    @Value("${catalogstudio.wholesale.store-purge-days:90}")
    private int storePurgeDays;

    @Transactional
    public Optional<StoreResponse> getMyStore(Long userId) {
        try {
            accessService.requireSupplierAccess(userId);
        } catch (ApiException ex) {
            // Seat users still need the store payload so the UI can hide Subscription
            // and show "ask the owner to recharge" instead of bouncing to seller billing.
            if (!accessService.hasStaffSeat(userId)) {
                throw ex;
            }
        }
        teamService.activateOnLogin(userId);
        return workspaceService.findWorkspace(userId)
                .map(ws -> {
                    if (ws.hidden()) {
                        // Minimal payload so UI can show purge messaging without listing store data.
                        WholesaleStore store = ws.store();
                        return new StoreResponse(
                                store.getUuid(),
                                store.getStoreName(),
                                store.getSlug(),
                                null, null, null, null, null, null,
                                store.getStatus().name(),
                                0,
                                List.of(),
                                null, null, null, null, null, null, store.getGstPercent(),
                                null, null, null, null, null, null, null, null, null, null,
                                store.getDeletionRequestedAt(),
                                store.getDeletionVisibleUntil(),
                                store.getPurgeAfter(),
                                true,
                                false,
                                true,
                                ws.role().name(),
                                List.of());
                    }
                    return mapper.store(ws.store(), true, ws);
                });
    }

    /**
     * Verifies GSTIN via gstinapi and returns the locked store name (trade name, else legal name).
     * Does not create the store.
     */
    @Transactional(readOnly = true)
    public GstLookupResponse lookupGst(Long userId, GstLookupRequest request) {
        accessService.requireSupplier(userId);
        String gstin = GstVerificationService.normalizeGstin(request.gstin());
        gstMultiStoreAllowService.assertGstinAvailableForLookup(gstin);
        GstLookupNames gst = gstVerificationService.lookup(gstin);
        return new GstLookupResponse(
                gst.gstin(),
                gst.legalName(),
                gst.tradeName(),
                gst.storeName(),
                gst.status());
    }

    @Transactional
    public StoreResponse create(Long userId, StoreCreateRequest request) {
        workspaceService.requireOwnerSupplierPlan(userId);
        if (storeRepository.findByOwnerUserId(userId).isPresent()) {
            throw ApiException.conflict("You already have a wholesale store");
        }
        if (workspaceService.findWorkspace(userId).isPresent()) {
            throw ApiException.conflict("You already belong to a wholesale store team. Leave that team before creating your own store.");
        }
        String gstin = GstVerificationService.normalizeGstin(request.gstin());
        gstMultiStoreAllowService.assertGstinAvailableForCreate(gstin);
        List<WholesaleCategory> categories = resolveCategories(request.categoryIds());
        if (categories.isEmpty()) {
            throw ApiException.badRequest("Select at least one category for your store");
        }

        // Store name is always taken from GST (trade name preferred) — never trust a free-typed name.
        GstLookupNames gst = gstVerificationService.lookup(gstin);
        String storeName = gst.storeName();

        WholesaleStore store = WholesaleStore.builder()
                .ownerUserId(userId)
                .storeName(storeName)
                .slug(uniqueSlug(storeName))
                .gstin(gstin)
                .gstLegalName(StringUtils.hasText(gst.legalName()) ? gst.legalName() : storeName)
                .gstVerifiedAt(Instant.now())
                .gstVerificationStatus("VERIFIED")
                .description(trimToNull(request.description()))
                .city(trimToNull(request.city()))
                .state(trimToNull(request.state()))
                .addressLine(trimToNull(request.addressLine()))
                .pincode(trimToNull(request.pincode()))
                .phone(trimToNull(request.phone()))
                .email(trimToNull(request.email()))
                .gstPercent(resolveGstPercent(request.gstPercent()))
                .status(WholesaleStore.Status.ACTIVE)
                .build();
        try {
            store = storeRepository.saveAndFlush(store);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict("Store could not be created (duplicate store, name or GSTIN)");
        }
        syncCategories(store.getId(), categories);
        StoreWorkspace workspace = new StoreWorkspace(
                store,
                com.catalogstudio.wholesale.entity.WholesaleStoreMember.Role.OWNER,
                true,
                java.util.EnumSet.allOf(StorePermission.class),
                false,
                false,
                false);
        workspaceService.ensureOwnerMembership(store);
        domainEventPublisher.storeCreated(new SupplierStoreCreatedEvent(
                store.getUuid(),
                store.getOwnerUserId(),
                store.getStoreName(),
                store.getSlug(),
                store.getGstin(),
                Instant.now()));
        return mapper.store(store, true, workspace);
    }

    @Transactional
    public StoreResponse requestDeletion(Long userId, StoreDeletionRequest request) {
        StoreWorkspace workspace = workspaceService.requireWritable(userId, StorePermission.STORE_DELETE);
        WholesaleStore store = workspace.store();
        if (!workspace.owner()) {
            throw ApiException.forbidden("Only the store owner can delete the store.");
        }
        String confirm = request.confirmStoreName() == null ? "" : request.confirmStoreName().trim();
        if (!store.getStoreName().equalsIgnoreCase(confirm)) {
            throw ApiException.badRequest("Type the exact store name to confirm deletion.");
        }
        Instant now = Instant.now();
        int grace = Math.max(deletionGraceDays, 1);
        int purge = Math.max(storePurgeDays, grace + 1);
        store.setStatus(WholesaleStore.Status.CLOSING);
        store.setDeletionRequestedAt(now);
        store.setDeletionVisibleUntil(now.plus(grace, ChronoUnit.DAYS));
        store.setPurgeAfter(now.plus(purge, ChronoUnit.DAYS));
        store.setDeletionRevokedAt(null);
        store = storeRepository.save(store);
        return mapper.store(store, true, workspaceService.findWorkspace(userId).orElse(workspace));
    }

    @Transactional
    public StoreResponse revokeDeletion(Long userId) {
        StoreWorkspace workspace = workspaceService.findWorkspace(userId)
                .orElseThrow(() -> ApiException.notFound("Create your store first"));
        if (!workspace.can(StorePermission.STORE_DELETE) || !workspace.owner()) {
            throw ApiException.forbidden("Only the store owner can revoke store deletion.");
        }
        WholesaleStore store = workspace.store();
        if (store.getStatus() != WholesaleStore.Status.CLOSING || !workspace.canRevokeDeletion()) {
            throw ApiException.badRequest("Deletion can only be revoked within 3 days of the request.");
        }
        store.setStatus(WholesaleStore.Status.ACTIVE);
        store.setDeletionRevokedAt(Instant.now());
        store.setDeletionRequestedAt(null);
        store.setDeletionVisibleUntil(null);
        store.setPurgeAfter(null);
        store = storeRepository.save(store);
        return mapper.store(store, true, workspaceService.findWorkspace(userId).orElse(workspace));
    }

    @Transactional
    public StoreResponse update(Long userId, StoreUpdateRequest request) {
        StoreWorkspace workspace = workspaceService.requireWritable(userId, StorePermission.STORE_MANAGE);
        WholesaleStore store = workspace.store();
        if (store.getStatus() == WholesaleStore.Status.SUSPENDED) {
            throw ApiException.forbidden("This store is suspended. Contact support.");
        }
        if (request.description() != null) {
            store.setDescription(trimToNull(request.description()));
        }
        if (request.city() != null) {
            store.setCity(trimToNull(request.city()));
        }
        if (request.state() != null) {
            store.setState(trimToNull(request.state()));
        }
        if (request.addressLine() != null) {
            store.setAddressLine(trimToNull(request.addressLine()));
        }
        if (request.pincode() != null) {
            store.setPincode(trimToNull(request.pincode()));
        }
        if (request.pan() != null) {
            store.setPan(trimToNull(request.pan() == null ? null : request.pan().toUpperCase()));
        }
        if (StringUtils.hasText(request.phone())) {
            store.setPhone(request.phone().trim());
        }
        if (StringUtils.hasText(request.email())) {
            store.setEmail(request.email().trim());
        }
        if (request.gstPercent() != null) {
            store.setGstPercent(resolveGstPercent(request.gstPercent()));
        }
        applyBankDetails(userId, store, request);
        if (request.invoiceTerms() != null) {
            store.setInvoiceTerms(trimToNull(request.invoiceTerms()));
        }
        if (request.returnPolicyTitle() != null) {
            store.setReturnPolicyTitle(trimToNull(request.returnPolicyTitle()));
        }
        if (request.returnPolicyDescription() != null) {
            store.setReturnPolicyDescription(trimToNull(request.returnPolicyDescription()));
        }
        if (request.exchangePolicyTitle() != null) {
            store.setExchangePolicyTitle(trimToNull(request.exchangePolicyTitle()));
        }
        if (request.exchangePolicyDescription() != null) {
            store.setExchangePolicyDescription(trimToNull(request.exchangePolicyDescription()));
        }
        store = storeRepository.save(store);
        if (request.categoryIds() != null) {
            List<WholesaleCategory> categories = resolveCategories(request.categoryIds());
            if (categories.isEmpty()) {
                throw ApiException.badRequest("Select at least one category for your store");
            }
            syncCategories(store.getId(), categories);
        }
        return mapper.store(store, true, workspaceService.findWorkspace(userId).orElse(workspace));
    }

    /** Sends an OTP to the supplier's account email to authorise a bank detail change. */
    @Transactional
    public OtpIssueResponse requestBankOtp(Long userId, SupplierBankOtpRequest request) {
        WholesaleStore store = workspaceService.requireWritableStore(userId, StorePermission.STORE_MANAGE);
        if (store.getStatus() == WholesaleStore.Status.SUSPENDED) {
            throw ApiException.forbidden("This store is suspended. Contact support.");
        }
        String email = userDirectoryClient.findById(userId)
                .map(UserSnapshot::email)
                .filter(StringUtils::hasText)
                .orElse(store.getEmail());
        String payload = WholesaleOtpService.bankPayload(
                request.bankAccountName(),
                request.bankAccountNumber(),
                request.bankName(),
                request.bankIfsc(),
                request.bankBranch());
        WholesaleOtpService.IssuedOtp issued = otpService.issue(
                WholesaleOtpChallenge.Purpose.SUPPLIER_BANK_UPDATE,
                userId,
                email,
                payload,
                null,
                store.getId(),
                "Bank details for " + store.getStoreName());
        return new OtpIssueResponse(issued.challengeId(), issued.expiresAt(), issued.emailMasked());
    }

    /**
     * Applies bank fields sent in the update. Any change versus the stored values must be authorised by an OTP
     * issued for exactly the resulting bank details.
     */
    private void applyBankDetails(Long userId, WholesaleStore store, StoreUpdateRequest request) {
        String name = request.bankAccountName() != null
                ? trimToNull(request.bankAccountName()) : store.getBankAccountName();
        String number = request.bankAccountNumber() != null
                ? trimToNull(request.bankAccountNumber()) : store.getBankAccountNumber();
        String bank = request.bankName() != null ? trimToNull(request.bankName()) : store.getBankName();
        String ifsc = request.bankIfsc() != null
                ? trimToNull(request.bankIfsc() == null ? null : request.bankIfsc().toUpperCase())
                : store.getBankIfsc();
        String branch = request.bankBranch() != null ? trimToNull(request.bankBranch()) : store.getBankBranch();

        boolean changed = !Objects.equals(name, store.getBankAccountName())
                || !Objects.equals(number, store.getBankAccountNumber())
                || !Objects.equals(bank, store.getBankName())
                || !Objects.equals(ifsc, store.getBankIfsc())
                || !Objects.equals(branch, store.getBankBranch());
        if (!changed) {
            return;
        }
        if (request.bankOtpChallengeId() == null || !StringUtils.hasText(request.bankOtpCode())) {
            throw ApiException.badRequest("Verify the OTP sent to your email to change bank details");
        }
        otpService.consume(
                request.bankOtpChallengeId(),
                userId,
                WholesaleOtpChallenge.Purpose.SUPPLIER_BANK_UPDATE,
                request.bankOtpCode(),
                WholesaleOtpService.bankPayload(name, number, bank, ifsc, branch));
        store.setBankAccountName(name);
        store.setBankAccountNumber(number);
        store.setBankName(bank);
        store.setBankIfsc(ifsc);
        store.setBankBranch(branch);
    }

    /** Store for a supplier user (owner or seat), or 404 when none exists yet. */
    @Transactional(readOnly = true)
    public WholesaleStore requireStore(Long userId) {
        return workspaceService.requireVisibleStore(userId, StorePermission.STORE_VIEW);
    }

    private List<WholesaleCategory> resolveCategories(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Set<UUID> unique = new LinkedHashSet<>(ids);
        List<WholesaleCategory> found = categoryRepository.findByUuidIn(unique).stream()
                .filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus()))
                .toList();
        if (found.size() != unique.size()) {
            throw ApiException.badRequest("One or more selected categories are invalid");
        }
        return found;
    }

    private void syncCategories(Long storeId, List<WholesaleCategory> categories) {
        storeCategoryRepository.deleteByStoreId(storeId);
        storeCategoryRepository.saveAll(categories.stream()
                .map(c -> WholesaleStoreCategory.builder().storeId(storeId).categoryId(c.getId()).build())
                .toList());
    }

    private String uniqueSlug(String name) {
        String base = WholesaleSlugs.slugify(name, 150);
        if (base.isEmpty()) {
            base = "store";
        }
        String slug = base;
        int attempt = 0;
        while (storeRepository.existsBySlug(slug)) {
            attempt++;
            slug = base + "-" + (attempt < 3 ? String.valueOf(attempt + 1) : WholesaleSlugs.randomSuffix(5));
        }
        return slug;
    }

    private static BigDecimal resolveGstPercent(BigDecimal value) {
        if (value == null) {
            return new BigDecimal("18.00");
        }
        if (value.signum() < 0 || value.compareTo(new BigDecimal("100")) > 0) {
            throw ApiException.badRequest("GST percent must be between 0 and 100");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
