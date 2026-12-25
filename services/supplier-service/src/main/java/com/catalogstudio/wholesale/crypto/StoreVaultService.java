package com.catalogstudio.wholesale.crypto;

import com.catalogstudio.common.crypto.AesGcm;
import com.catalogstudio.common.crypto.DataKek;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.storage.StorageService;
import com.catalogstudio.wholesale.dto.StoreVaultAuditRow;
import com.catalogstudio.wholesale.dto.StoreVaultBreakGlassIssueResponse;
import com.catalogstudio.wholesale.dto.StoreVaultSetupResponse;
import com.catalogstudio.wholesale.dto.StoreVaultStatusResponse;
import com.catalogstudio.wholesale.entity.StoreVaultBreakGlass;
import com.catalogstudio.wholesale.entity.StoreVaultKey;
import com.catalogstudio.wholesale.entity.StoreVaultRecoveryCode;
import com.catalogstudio.wholesale.entity.WholesaleOrder;
import com.catalogstudio.wholesale.entity.WholesaleOrderItem;
import com.catalogstudio.wholesale.entity.WholesaleParty;
import com.catalogstudio.wholesale.entity.WholesalePartyEntry;
import com.catalogstudio.wholesale.entity.WholesalePartyPendingPost;
import com.catalogstudio.wholesale.repository.StoreVaultBreakGlassRepository;
import com.catalogstudio.wholesale.repository.StoreVaultKeyRepository;
import com.catalogstudio.wholesale.repository.StoreVaultRecoveryCodeRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderItemRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderRepository;
import com.catalogstudio.wholesale.repository.WholesalePartyEntryRepository;
import com.catalogstudio.wholesale.repository.WholesalePartyPendingPostRepository;
import com.catalogstudio.wholesale.repository.WholesalePartyRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import com.catalogstudio.wholesale.service.StoreWorkspace;
import com.catalogstudio.wholesale.service.StoreWorkspaceService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Owner-held bill vault. The raw store key is never stored. The bill DEK is
 * wrapped with a PBKDF2 key derived from that owner key, so the platform KEK
 * cannot open bill totals.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreVaultService {

    static final int KDF_ITERATIONS = 210_000;
    static final long UNLOCK_TTL_SECONDS = 7L * 24 * 60 * 60;
    static final int RECOVERY_CODE_COUNT = 8;
    static final long BREAK_GLASS_MAX_HOURS = 2;
    private static final int MAX_FAILURES = 8;
    private static final long FAILURE_WINDOW_SECONDS = 15 * 60;
    private static final String PDF_PREFIX = "vaultpdf:v1:";
    private static final String BUYER_PDF_PREFIX = "buyerpdf:v1:";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StoreVaultKeyRepository vaultRepository;
    private final StoreVaultRecoveryCodeRepository recoveryRepository;
    private final StoreVaultBreakGlassRepository breakGlassRepository;
    private final WholesaleOrderRepository orderRepository;
    private final WholesaleOrderItemRepository itemRepository;
    private final WholesalePartyRepository partyRepository;
    private final WholesalePartyEntryRepository partyEntryRepository;
    private final WholesalePartyPendingPostRepository pendingPostRepository;
    private final StoreWorkspaceService workspaceService;
    private final StorageService storageService;
    private final StoreVaultUnlockCache unlockCache;
    private final StoreVaultAuditService auditService;

    private final ConcurrentHashMap<Long, FailureWindow> failures = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Boolean> sealingCache = new ConcurrentHashMap<>();
    private final ThreadLocal<Boolean> rewrapping = ThreadLocal.withInitial(() -> false);

    public boolean rewrapping() {
        return Boolean.TRUE.equals(rewrapping.get());
    }

    public static ApiException locked() {
        return new ApiException(
                HttpStatus.LOCKED,
                "Bill and khata totals are locked. Open Settings, then Data security, and enter the store bill key.",
                "STORE_VAULT_LOCKED");
    }

    @Transactional(readOnly = true)
    public StoreVaultStatusResponse status(Long userId) {
        return workspaceService.findWorkspace(userId)
                .map(this::statusOf)
                .orElseGet(() -> emptyStatus("Create a store to turn on the owner bill key."));
    }

    @Transactional
    public StoreVaultSetupResponse setup(Long userId) {
        StoreWorkspace workspace = requireOwner(userId);
        Long storeId = workspace.store().getId();
        StoreVaultKey existing = vaultRepository.findById(storeId).orElse(null);
        if (existing != null && existing.isSealingEnabled()) {
            throw ApiException.conflict("This store already has a bill key. Rotate it if the key was shared.");
        }
        String vaultKey = newVaultKey();
        byte[] dek = AesGcm.randomKey();
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        StoreVaultKey row = existing == null ? new StoreVaultKey() : existing;
        row.setStoreId(storeId);
        row.setKdfSalt(Base64.getEncoder().encodeToString(salt));
        row.setKdfIterations(KDF_ITERATIONS);
        row.setWrappedDek("wrap:v1:" + AesGcm.wrapKey(derive(vaultKey, salt, KDF_ITERATIONS), dek));
        row.setKeyVersion(existing == null ? 1 : existing.getKeyVersion() + 1);
        row.setSealingEnabled(false);
        row.setRotationRequired(false);
        row.setRotationReason(null);
        row.setCreatedAt(existing == null ? Instant.now() : existing.getCreatedAt());
        row.setConfirmedAt(null);
        vaultRepository.save(row);
        List<String> recoveryCodes = replaceRecoveryCodes(storeId, dek);
        sealingCache.put(storeId, false);
        remember(storeId, dek, Instant.now().plusSeconds(UNLOCK_TTL_SECONDS));
        auditService.record(storeId, "SETUP", "Owner created a store bill key");
        return new StoreVaultSetupResponse(
                vaultKey,
                "Save this key and the recovery codes offline now. Catalog Studio cannot show them again. Bills stay readable until you confirm the key.",
                recoveryCodes);
    }

    @Transactional
    public StoreVaultStatusResponse confirm(Long userId, String vaultKey, Boolean savedAcknowledged) {
        if (!Boolean.TRUE.equals(savedAcknowledged)) {
            throw ApiException.badRequest("Confirm that the store bill key and recovery codes are saved offline.");
        }
        StoreWorkspace workspace = requireOwner(userId);
        Long storeId = workspace.store().getId();
        StoreVaultKey row = vaultRepository.findById(storeId)
                .orElseThrow(() -> ApiException.badRequest("Create the store bill key first."));
        byte[] dek = unwrapOrReject(storeId, row, vaultKey);
        if (recoveryRepository.countByStoreIdAndUsedAtIsNull(storeId) == 0) {
            throw ApiException.badRequest("Create recovery codes first. Recreate the bill key if this setup started before recovery codes existed.");
        }
        remember(storeId, dek, Instant.now().plusSeconds(UNLOCK_TTL_SECONDS));
        row.setSealingEnabled(true);
        row.setConfirmedAt(Instant.now());
        vaultRepository.save(row);
        sealingCache.put(storeId, true);
        sealPending(storeId);
        auditService.record(storeId, "CONFIRM", "Owner confirmed the store bill key");
        return statusOf(workspace);
    }

    @Transactional
    public StoreVaultStatusResponse unlock(Long userId, String vaultKey) {
        StoreWorkspace workspace = requireUnlockAccess(userId);
        Long storeId = workspace.store().getId();
        StoreVaultKey row = vaultRepository.findById(storeId)
                .orElseThrow(() -> ApiException.badRequest("This store has not created a bill key yet."));
        byte[] dek = unwrapOrReject(storeId, row, vaultKey);
        remember(storeId, dek, Instant.now().plusSeconds(UNLOCK_TTL_SECONDS));
        if (row.isSealingEnabled()) {
            sealPending(storeId);
        }
        auditService.record(storeId, "UNLOCK", "Store bill key unlocked bills and khata");
        return statusOf(workspace);
    }

    @Transactional
    public StoreVaultStatusResponse recover(Long userId, String recoveryCode) {
        StoreWorkspace workspace = requireOwner(userId);
        Long storeId = workspace.store().getId();
        StoreVaultKey row = vaultRepository.findById(storeId)
                .orElseThrow(() -> ApiException.badRequest("This store has not created a bill key yet."));
        byte[] dek = unwrapRecoveryOrReject(storeId, recoveryCode);
        remember(storeId, dek, Instant.now().plusSeconds(UNLOCK_TTL_SECONDS));
        if (row.isSealingEnabled()) {
            sealPending(storeId);
            row.setRotationRequired(true);
            row.setRotationReason("RECOVERY");
            vaultRepository.save(row);
        }
        auditService.record(storeId, "RECOVER", "Owner used a recovery code");
        return statusOf(workspace);
    }

    @Transactional
    public StoreVaultSetupResponse issueRecoveryCodes(Long userId, String vaultKey) {
        StoreWorkspace workspace = requireOwner(userId);
        Long storeId = workspace.store().getId();
        StoreVaultKey row = vaultRepository.findById(storeId)
                .orElseThrow(() -> ApiException.badRequest("Create the store bill key first."));
        byte[] dek = unwrapOrReject(storeId, row, vaultKey);
        remember(storeId, dek, Instant.now().plusSeconds(UNLOCK_TTL_SECONDS));
        if (row.isSealingEnabled()) {
            sealPending(storeId);
        }
        List<String> codes = replaceRecoveryCodes(storeId, dek);
        auditService.record(storeId, "RECOVERY_ISSUE", "Owner created new recovery codes");
        return new StoreVaultSetupResponse(
                null,
                "Save these recovery codes offline. Old unused codes no longer work. Catalog Studio cannot show them again.",
                codes);
    }

    @Transactional
    public StoreVaultStatusResponse lock(Long userId) {
        StoreWorkspace workspace = requireUnlockAccess(userId);
        Long storeId = workspace.store().getId();
        unlockCache.evict(storeId);
        auditService.record(storeId, "LOCK", "Store bills and khata locked");
        return statusOf(workspace);
    }

    @Transactional
    public StoreVaultSetupResponse rotate(Long userId, String currentKey, String newKey) {
        StoreWorkspace workspace = requireOwner(userId);
        Long storeId = workspace.store().getId();
        StoreVaultKey row = vaultRepository.findById(storeId)
                .orElseThrow(() -> ApiException.badRequest("Create the store bill key first."));
        if (!row.isSealingEnabled()) {
            throw ApiException.badRequest("Confirm the current bill key before rotating it.");
        }
        byte[] oldDek;
        if (StringUtils.hasText(currentKey)) {
            oldDek = unwrapOrReject(storeId, row, currentKey);
        } else if (row.isRotationRequired() && unlocked(storeId)) {
            oldDek = requireDek(storeId);
        } else {
            throw ApiException.badRequest("Enter the current bill key to rotate. After recovery, rotate while the store is still unlocked.");
        }
        remember(storeId, oldDek, Instant.now().plusSeconds(UNLOCK_TTL_SECONDS));
        String nextKey = StringUtils.hasText(newKey) ? newKey.trim() : newVaultKey();
        if (StringUtils.hasText(currentKey) && normalize(nextKey).equals(normalize(currentKey))) {
            throw ApiException.badRequest("Choose a new bill key that is different from the current key.");
        }
        byte[] newDek = AesGcm.randomKey();
        reencryptAll(storeId, oldDek, newDek);
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        row.setKdfSalt(Base64.getEncoder().encodeToString(salt));
        row.setKdfIterations(KDF_ITERATIONS);
        row.setWrappedDek("wrap:v1:" + AesGcm.wrapKey(derive(nextKey, salt, KDF_ITERATIONS), newDek));
        row.setKeyVersion(row.getKeyVersion() + 1);
        row.setRotatedAt(Instant.now());
        row.setRotationRequired(false);
        row.setRotationReason(null);
        vaultRepository.save(row);
        revokeOpenGrants(storeId, "Rotated after key change");
        List<String> recoveryCodes = replaceRecoveryCodes(storeId, newDek);
        remember(storeId, newDek, Instant.now().plusSeconds(UNLOCK_TTL_SECONDS));
        sealPending(storeId);
        auditService.record(storeId, "ROTATE", "Owner rotated the store bill key");
        return new StoreVaultSetupResponse(
                nextKey,
                "Save the new key and recovery codes offline. The old key and old recovery codes no longer open these bills.",
                recoveryCodes);
    }

    @Transactional
    public StoreVaultBreakGlassIssueResponse issueBreakGlass(Long userId, String vaultKey, String ticketRef, Integer hours) {
        StoreWorkspace workspace = requireOwner(userId);
        Long storeId = workspace.store().getId();
        StoreVaultKey row = vaultRepository.findById(storeId)
                .orElseThrow(() -> ApiException.badRequest("Create the store bill key first."));
        if (!row.isSealingEnabled()) {
            throw ApiException.badRequest("Confirm the bill key before creating a support grant.");
        }
        byte[] dek = unwrapOrReject(storeId, row, vaultKey);
        remember(storeId, dek, Instant.now().plusSeconds(UNLOCK_TTL_SECONDS));
        sealPending(storeId);
        revokeOpenGrants(storeId, "Replaced by a new support grant");
        int windowHours = hours == null ? (int) BREAK_GLASS_MAX_HOURS : Math.min(hours, (int) BREAK_GLASS_MAX_HOURS);
        String grantCode = newPrefixedKey("CSBG");
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        StoreVaultBreakGlass grant = new StoreVaultBreakGlass();
        grant.setStoreId(storeId);
        grant.setGrantHash(hashCode(grantCode));
        grant.setKdfSalt(Base64.getEncoder().encodeToString(salt));
        grant.setKdfIterations(KDF_ITERATIONS);
        grant.setWrappedDek("wrap:v1:" + AesGcm.wrapKey(derive(grantCode, salt, KDF_ITERATIONS), dek));
        grant.setIssuedBy(userId);
        grant.setTicketRef(StringUtils.hasText(ticketRef) ? ticketRef.trim() : null);
        grant.setExpiresAt(Instant.now().plusSeconds(windowHours * 3600L));
        breakGlassRepository.save(grant);
        auditService.record(storeId, "BREAK_GLASS_ISSUE", "Owner issued a time-limited support grant");
        return new StoreVaultBreakGlassIssueResponse(
                grantCode,
                grant.getExpiresAt(),
                "Give this one-time support code to Catalog Studio support. It expires in "
                        + windowHours + " hour(s). After support finishes, rotate the store bill key.");
    }

    @Transactional
    public StoreVaultStatusResponse revokeBreakGlass(Long userId) {
        StoreWorkspace workspace = requireOwner(userId);
        Long storeId = workspace.store().getId();
        revokeOpenGrants(storeId, "Owner revoked the support grant");
        unlockCache.evict(storeId);
        auditService.record(storeId, "BREAK_GLASS_REVOKE", "Owner revoked support access and locked the store");
        return statusOf(workspace);
    }

    @Transactional
    public StoreVaultStatusResponse redeemBreakGlass(Long storeId, Long adminUserId, String grantCode) {
        expireDueGrants();
        StoreVaultBreakGlass grant = breakGlassRepository.findByGrantHash(hashCode(grantCode))
                .orElseThrow(() -> ApiException.unauthorized("That support grant is not valid."));
        if (!storeId.equals(grant.getStoreId())
                || grant.getRevokedAt() != null
                || grant.getRedeemedAt() != null
                || grant.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.unauthorized("That support grant is not valid.");
        }
        byte[] dek = unwrapGrant(grant, grantCode);
        remember(storeId, dek, grant.getExpiresAt());
        grant.setRedeemedBy(adminUserId);
        grant.setRedeemedAt(Instant.now());
        breakGlassRepository.save(grant);
        StoreVaultKey row = vaultRepository.findById(storeId).orElse(null);
        if (row != null && row.isSealingEnabled()) {
            sealPending(storeId);
            row.setRotationRequired(true);
            row.setRotationReason("BREAK_GLASS");
            vaultRepository.save(row);
        }
        auditService.record(storeId, SecurityUtils.optionalUser().orElse(null), "BREAK_GLASS_UNLOCK",
                "Support redeemed a time-limited grant");
        return adminStatus(storeId);
    }

    @Transactional(readOnly = true)
    public List<StoreVaultAuditRow> audit(Long userId) {
        StoreWorkspace workspace = requireOwner(userId);
        return auditService.recent(workspace.store().getId());
    }

    public boolean sealingEnabled(Long storeId) {
        if (storeId == null) {
            return false;
        }
        Boolean cached = sealingCache.get(storeId);
        if (cached != null) {
            return cached;
        }
        boolean enabled = vaultRepository.findById(storeId).map(StoreVaultKey::isSealingEnabled).orElse(false);
        sealingCache.put(storeId, enabled);
        return enabled;
    }

    public boolean unlocked(Long storeId) {
        return dekIfUnlocked(storeId) != null;
    }

    public byte[] dekIfUnlocked(Long storeId) {
        return unlockCache.get(storeId);
    }

    public byte[] requireDek(Long storeId) {
        byte[] dek = dekIfUnlocked(storeId);
        if (dek == null) {
            throw locked();
        }
        return dek;
    }

    public byte[] protectPdf(Long storeId, byte[] pdf) {
        if (pdf == null || !sealingEnabled(storeId)) {
            return pdf;
        }
        byte[] dek = dekIfUnlocked(storeId);
        if (dek == null) {
            return wrapBuyerPdf(pdf);
        }
        byte[] packed = AesGcm.encrypt(dek, pdf);
        byte[] prefix = PDF_PREFIX.getBytes(StandardCharsets.US_ASCII);
        byte[] out = new byte[prefix.length + packed.length];
        System.arraycopy(prefix, 0, out, 0, prefix.length);
        System.arraycopy(packed, 0, out, prefix.length, packed.length);
        return out;
    }

    public byte[] revealPdf(Long storeId, byte[] stored) {
        if (buyerPdf(stored)) {
            requireDek(storeId);
            return unwrapBuyerPdf(stored);
        }
        if (!vaultPdf(stored)) {
            return stored;
        }
        byte[] dek = requireDek(storeId);
        byte[] prefix = PDF_PREFIX.getBytes(StandardCharsets.US_ASCII);
        byte[] packed = new byte[stored.length - prefix.length];
        System.arraycopy(stored, prefix.length, packed, 0, packed.length);
        return AesGcm.decrypt(dek, packed);
    }

    public static boolean buyerPdf(byte[] stored) {
        return hasPrefix(stored, BUYER_PDF_PREFIX);
    }

    public static boolean vaultPdf(byte[] stored) {
        if (stored == null || stored.length < PDF_PREFIX.length()) {
            return false;
        }
        byte[] prefix = PDF_PREFIX.getBytes(StandardCharsets.US_ASCII);
        for (int i = 0; i < prefix.length; i++) {
            if (stored[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    public String pdfUrlFor(WholesaleOrder order, boolean buyerView) {
        if (order == null || !StringUtils.hasText(order.getBillPdfUrl())) {
            return order == null ? null : order.getBillPdfUrl();
        }
        if (!StringUtils.hasText(order.storedBillAmountsEnc()) && !sealingEnabled(order.getStoreId())) {
            return order.getBillPdfUrl();
        }
        String role = buyerView ? "buyer" : "supplier";
        return "/api/v1/wholesale/" + role + "/orders/" + order.getUuid() + "/bill.pdf";
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void expireBreakGlassJob() {
        expireDueGrants();
    }

    private StoreVaultStatusResponse statusOf(StoreWorkspace workspace) {
        Long storeId = workspace.store().getId();
        StoreVaultKey row = vaultRepository.findById(storeId).orElse(null);
        long sealed = orderRepository.countByStoreIdAndBillAmountsEncIsNotNull(storeId);
        long pending = orderRepository.countByStoreIdAndBillAmountsEncIsNull(storeId);
        boolean unlocked = unlocked(storeId);
        boolean numericCleared = sealed > 0 && orderRepository.countSealedWithClearedTotals(storeId) == sealed;
        StoreVaultBreakGlass active = activeGrant(storeId);
        String hint;
        if (row == null) {
            hint = "Bills are still readable by Catalog Studio servers. Create a store bill key to lock totals.";
        } else if (!row.isSealingEnabled()) {
            hint = "Key created. Save the recovery codes, tick that you saved them, then confirm to seal bills and khata.";
        } else if (recoveryRepository.countByStoreIdAndUsedAtIsNull(storeId) == 0) {
            hint = "Create recovery codes now with the current bill key. Without them, a lost key cannot be recovered.";
        } else if (row.isRotationRequired()) {
            hint = "Rotate the store bill key now. A recovery code or support grant was used.";
        } else if (partyRepository.countByStoreIdAndPartyAmountsEncIsNull(storeId) > 0) {
            hint = unlocked
                    ? "Khata balances are being sealed with the store key."
                    : "Unlock once to seal khata balances with the same store key.";
        } else if (!unlocked) {
            hint = "Bill and khata totals are sealed. Catalog Studio cannot read rupee amounts until someone enters the store key.";
        } else {
            hint = "Store is unlocked on this server. Lock it to prove Catalog Studio cannot read bill totals.";
        }
        return new StoreVaultStatusResponse(
                true,
                workspace.owner(),
                row != null,
                row != null && row.isSealingEnabled(),
                unlocked,
                sealed,
                pending,
                numericCleared,
                hint,
                recoveryRepository.countByStoreIdAndUsedAtIsNull(storeId),
                row != null && row.isRotationRequired(),
                row == null ? null : row.getRotationReason(),
                active != null,
                active == null ? null : active.getExpiresAt(),
                unlockCache.sharedCacheAvailable());
    }

    private StoreVaultStatusResponse adminStatus(Long storeId) {
        StoreVaultKey row = vaultRepository.findById(storeId).orElse(null);
        StoreVaultBreakGlass active = activeGrant(storeId);
        return new StoreVaultStatusResponse(
                true,
                false,
                row != null,
                row != null && row.isSealingEnabled(),
                unlocked(storeId),
                orderRepository.countByStoreIdAndBillAmountsEncIsNotNull(storeId),
                orderRepository.countByStoreIdAndBillAmountsEncIsNull(storeId),
                false,
                "Support grant opened this store until the grant expires. The owner must rotate the bill key afterwards.",
                recoveryRepository.countByStoreIdAndUsedAtIsNull(storeId),
                row != null && row.isRotationRequired(),
                row == null ? null : row.getRotationReason(),
                active != null,
                active == null ? null : active.getExpiresAt(),
                unlockCache.sharedCacheAvailable());
    }

    private static StoreVaultStatusResponse emptyStatus(String hint) {
        return new StoreVaultStatusResponse(
                false, false, false, false, false, 0, 0, false, hint,
                0, false, null, false, null, false);
    }

    void sealPending(Long storeId) {
        applyPendingKhata(storeId);
        for (int page = 0; page < 200; page++) {
            List<WholesaleOrder> batch = orderRepository
                    .findByStoreIdAndBillAmountsEncIsNull(storeId, PageRequest.of(0, 50))
                    .getContent();
            if (batch.isEmpty()) {
                break;
            }
            for (WholesaleOrder order : batch) {
                List<WholesaleOrderItem> items = itemRepository.findByOrderIdOrderByIdAsc(order.getId());
                for (WholesaleOrderItem item : items) {
                    if (item.getStoreId() == null) {
                        item.setStoreId(storeId);
                    }
                }
                itemRepository.saveAll(items);
                resealPdf(order);
                orderRepository.save(order);
            }
            orderRepository.flush();
            itemRepository.flush();
        }
        sealBuyerCopies(storeId);
        sealKhata(storeId);
    }

    private void sealBuyerCopies(Long storeId) {
        for (int page = 0; page < 200; page++) {
            List<WholesaleOrder> batch = orderRepository
                    .findByStoreIdAndBillAmountsEncIsNotNullAndBuyerAmountsEncIsNull(storeId, PageRequest.of(0, 50))
                    .getContent();
            if (batch.isEmpty()) {
                break;
            }
            for (WholesaleOrder order : batch) {
                List<WholesaleOrderItem> items = itemRepository.findByOrderIdOrderByIdAsc(order.getId());
                itemRepository.saveAll(items);
                orderRepository.save(order);
            }
            orderRepository.flush();
            itemRepository.flush();
        }
        for (int page = 0; page < 400; page++) {
            List<WholesaleOrderItem> batch = itemRepository
                    .findByStoreIdAndItemAmountsEncIsNotNullAndBuyerItemAmountsEncIsNull(storeId, PageRequest.of(0, 50))
                    .getContent();
            if (batch.isEmpty()) {
                break;
            }
            itemRepository.saveAll(batch);
            itemRepository.flush();
        }
    }

    private void sealKhata(Long storeId) {
        for (int page = 0; page < 200; page++) {
            List<WholesaleParty> batch = partyRepository
                    .findByStoreIdAndPartyAmountsEncIsNull(storeId, PageRequest.of(0, 50))
                    .getContent();
            if (batch.isEmpty()) {
                break;
            }
            partyRepository.saveAll(batch);
            partyRepository.flush();
        }
        for (int page = 0; page < 400; page++) {
            List<WholesalePartyEntry> batch = partyEntryRepository
                    .findByStoreIdAndEntryAmountsEncIsNull(storeId, PageRequest.of(0, 50))
                    .getContent();
            if (batch.isEmpty()) {
                break;
            }
            partyEntryRepository.saveAll(batch);
            partyEntryRepository.flush();
        }
    }

    private void applyPendingKhata(Long storeId) {
        List<WholesalePartyPendingPost> pending = pendingPostRepository.findByStoreIdAndAppliedAtIsNullOrderByIdAsc(storeId);
        for (WholesalePartyPendingPost post : pending) {
            WholesaleParty party = partyRepository.findByUuidAndStoreId(post.getPartyUuid(), storeId).orElse(null);
            if (party == null) {
                post.setAppliedAt(Instant.now());
                pendingPostRepository.save(post);
                continue;
            }
            BigDecimal current = party.getCurrentBalance() == null ? BigDecimal.ZERO : party.getCurrentBalance();
            BigDecimal next = current.add(post.resolvedAmount()).setScale(2, RoundingMode.HALF_UP);
            party.setCurrentBalance(next);
            partyRepository.save(party);
            partyEntryRepository.save(WholesalePartyEntry.builder()
                    .storeId(storeId)
                    .partyId(party.getId())
                    .entryType(WholesalePartyEntry.EntryType.DEBIT_BILL)
                    .amount(post.resolvedAmount())
                    .balanceAfter(next)
                    .referenceId(post.getReferenceId())
                    .note(post.getNote())
                    .actorUserId(post.getActorUserId())
                    .build());
            post.setAppliedAt(Instant.now());
            pendingPostRepository.save(post);
        }
    }

    private void reencryptAll(Long storeId, byte[] oldDek, byte[] newDek) {
        remember(storeId, oldDek, Instant.now().plusSeconds(UNLOCK_TTL_SECONDS));
        rewrapping.set(true);
        try {
            for (int page = 0; page < 400; page++) {
                List<WholesaleOrder> batch = orderRepository
                        .findByStoreId(storeId, PageRequest.of(page, 50))
                        .getContent();
                if (batch.isEmpty()) {
                    break;
                }
                for (WholesaleOrder order : batch) {
                    List<WholesaleOrderItem> items = itemRepository.findByOrderIdOrderByIdAsc(order.getId());
                    if (StringUtils.hasText(order.storedBillAmountsEnc())) {
                        order.rewrapBillAmounts(oldDek, newDek);
                    }
                    for (WholesaleOrderItem item : items) {
                        item.rewrapItemAmounts(oldDek, newDek);
                    }
                    itemRepository.saveAll(items);
                    resealPdf(order, newDek);
                    orderRepository.save(order);
                }
                orderRepository.flush();
                itemRepository.flush();
            }
            for (int page = 0; page < 400; page++) {
                List<WholesaleParty> batch = partyRepository.findByStoreId(storeId, PageRequest.of(page, 50)).getContent();
                if (batch.isEmpty()) {
                    break;
                }
                for (WholesaleParty party : batch) {
                    party.rewrapPartyAmounts(oldDek, newDek);
                }
                partyRepository.saveAll(batch);
                partyRepository.flush();
            }
            for (int page = 0; page < 800; page++) {
                List<WholesalePartyEntry> batch = partyEntryRepository.findByStoreId(storeId, PageRequest.of(page, 50)).getContent();
                if (batch.isEmpty()) {
                    break;
                }
                for (WholesalePartyEntry entry : batch) {
                    entry.rewrapEntryAmounts(oldDek, newDek);
                }
                partyEntryRepository.saveAll(batch);
                partyEntryRepository.flush();
            }
        } finally {
            rewrapping.remove();
        }
    }

    private void resealPdf(WholesaleOrder order) {
        byte[] dek = dekIfUnlocked(order.getStoreId());
        if (dek != null) {
            resealPdf(order, dek);
        }
    }

    private void resealPdf(WholesaleOrder order, byte[] dek) {
        if (!StringUtils.hasText(order.getBillPdfStorageKey())) {
            return;
        }
        try {
            byte[] stored = storageService.read(order.getBillPdfStorageKey());
            byte[] plain = vaultPdf(stored)
                    ? AesGcm.decrypt(dekIfUnlocked(order.getStoreId()), stripPdf(stored))
                    : buyerPdf(stored) ? unwrapBuyerPdf(stored) : stored;
            byte[] packed = AesGcm.encrypt(dek, plain);
            byte[] prefix = PDF_PREFIX.getBytes(StandardCharsets.US_ASCII);
            byte[] out = new byte[prefix.length + packed.length];
            System.arraycopy(prefix, 0, out, 0, prefix.length);
            System.arraycopy(packed, 0, out, prefix.length, packed.length);
            StorageService.StoredFile next = storageService.storeBytes(out, "application/octet-stream");
            String previous = order.getBillPdfStorageKey();
            order.setBillPdfStorageKey(next.storageKey());
            order.setBillPdfUrl(next.publicUrl());
            try {
                storageService.delete(previous);
            } catch (RuntimeException ignored) {
                // Old public file is no longer referenced.
            }
        } catch (RuntimeException ex) {
            log.warn("Could not reseal bill PDF for order {}: {}", order.getId(), ex.toString());
        }
    }

    private static byte[] stripPdf(byte[] stored) {
        return stripPrefix(stored, PDF_PREFIX);
    }

    private static byte[] wrapBuyerPdf(byte[] pdf) {
        byte[] packed = AesGcm.encrypt(DataKek.primaryKey(), pdf);
        return withPrefix(BUYER_PDF_PREFIX, packed);
    }

    private static byte[] unwrapBuyerPdf(byte[] stored) {
        return AesGcm.decrypt(DataKek.primaryKey(), stripPrefix(stored, BUYER_PDF_PREFIX));
    }

    private static boolean hasPrefix(byte[] stored, String prefixText) {
        if (stored == null) {
            return false;
        }
        byte[] prefix = prefixText.getBytes(StandardCharsets.US_ASCII);
        if (stored.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (stored[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static byte[] withPrefix(String prefixText, byte[] packed) {
        byte[] prefix = prefixText.getBytes(StandardCharsets.US_ASCII);
        byte[] out = new byte[prefix.length + packed.length];
        System.arraycopy(prefix, 0, out, 0, prefix.length);
        System.arraycopy(packed, 0, out, prefix.length, packed.length);
        return out;
    }

    private static byte[] stripPrefix(byte[] stored, String prefixText) {
        byte[] prefix = prefixText.getBytes(StandardCharsets.US_ASCII);
        byte[] packed = new byte[stored.length - prefix.length];
        System.arraycopy(stored, prefix.length, packed, 0, packed.length);
        return packed;
    }

    private StoreWorkspace requireOwner(Long userId) {
        StoreWorkspace workspace = workspaceService.requireVisible(userId, StorePermission.STORE_MANAGE);
        if (!workspace.owner()) {
            throw ApiException.forbidden("Only the store owner can create or rotate the bill key.");
        }
        return workspace;
    }

    private StoreWorkspace requireUnlockAccess(Long userId) {
        return workspaceService.requireVisibleAny(userId, StorePermission.BILL_READ, StorePermission.KHATA_MANAGE);
    }

    private byte[] unwrapOrReject(Long storeId, StoreVaultKey row, String vaultKey) {
        rejectIfThrottled(storeId);
        try {
            byte[] salt = Base64.getDecoder().decode(row.getKdfSalt());
            String wrapped = row.getWrappedDek().startsWith("wrap:v1:")
                    ? row.getWrappedDek().substring("wrap:v1:".length())
                    : row.getWrappedDek();
            byte[] dek = AesGcm.unwrapKey(derive(vaultKey, salt, row.getKdfIterations()), wrapped);
            failures.remove(storeId);
            return dek;
        } catch (RuntimeException ex) {
            recordFailure(storeId);
            throw ApiException.unauthorized("That store bill key is not correct.");
        }
    }

    private byte[] unwrapRecoveryOrReject(Long storeId, String recoveryCode) {
        rejectIfThrottled(storeId);
        StoreVaultRecoveryCode match = recoveryRepository.findByStoreIdAndUsedAtIsNull(storeId).stream()
                .filter(row -> hashCode(recoveryCode).equals(row.getCodeHash()))
                .findFirst()
                .orElse(null);
        if (match == null) {
            recordFailure(storeId);
            throw ApiException.unauthorized("That recovery code is not correct.");
        }
        try {
            byte[] salt = Base64.getDecoder().decode(match.getKdfSalt());
            String wrapped = match.getWrappedDek().startsWith("wrap:v1:")
                    ? match.getWrappedDek().substring("wrap:v1:".length())
                    : match.getWrappedDek();
            byte[] dek = AesGcm.unwrapKey(derive(recoveryCode, salt, match.getKdfIterations()), wrapped);
            match.setUsedAt(Instant.now());
            recoveryRepository.save(match);
            failures.remove(storeId);
            return dek;
        } catch (RuntimeException ex) {
            recordFailure(storeId);
            throw ApiException.unauthorized("That recovery code is not correct.");
        }
    }

    private byte[] unwrapGrant(StoreVaultBreakGlass grant, String grantCode) {
        try {
            byte[] salt = Base64.getDecoder().decode(grant.getKdfSalt());
            String wrapped = grant.getWrappedDek().startsWith("wrap:v1:")
                    ? grant.getWrappedDek().substring("wrap:v1:".length())
                    : grant.getWrappedDek();
            return AesGcm.unwrapKey(derive(grantCode, salt, grant.getKdfIterations()), wrapped);
        } catch (RuntimeException ex) {
            throw ApiException.unauthorized("That support grant is not valid.");
        }
    }

    private List<String> replaceRecoveryCodes(Long storeId, byte[] dek) {
        recoveryRepository.deleteByStoreId(storeId);
        recoveryRepository.flush();
        List<String> codes = new ArrayList<>();
        for (int i = 0; i < RECOVERY_CODE_COUNT; i++) {
            String code = newPrefixedKey("CSRC");
            byte[] salt = new byte[16];
            RANDOM.nextBytes(salt);
            StoreVaultRecoveryCode row = new StoreVaultRecoveryCode();
            row.setStoreId(storeId);
            row.setCodeHash(hashCode(code));
            row.setKdfSalt(Base64.getEncoder().encodeToString(salt));
            row.setKdfIterations(KDF_ITERATIONS);
            row.setWrappedDek("wrap:v1:" + AesGcm.wrapKey(derive(code, salt, KDF_ITERATIONS), dek));
            recoveryRepository.save(row);
            codes.add(code);
        }
        return codes;
    }

    private void remember(Long storeId, byte[] dek, Instant expiresAt) {
        unlockCache.put(storeId, dek, expiresAt);
    }

    private void rejectIfThrottled(Long storeId) {
        FailureWindow window = failures.get(storeId);
        if (window != null && window.count() >= MAX_FAILURES && window.startedAt().plusSeconds(FAILURE_WINDOW_SECONDS).isAfter(Instant.now())) {
            throw ApiException.tooManyRequests("Too many wrong bill key attempts. Wait 15 minutes and try again.");
        }
    }

    private void recordFailure(Long storeId) {
        failures.compute(storeId, (id, current) -> {
            Instant now = Instant.now();
            if (current == null || current.startedAt().plusSeconds(FAILURE_WINDOW_SECONDS).isBefore(now)) {
                return new FailureWindow(1, now);
            }
            return new FailureWindow(current.count() + 1, current.startedAt());
        });
    }

    private StoreVaultBreakGlass activeGrant(Long storeId) {
        return breakGlassRepository.findByStoreIdAndRevokedAtIsNullAndExpiresAtAfter(storeId, Instant.now())
                .stream()
                .findFirst()
                .orElse(null);
    }

    private void revokeOpenGrants(Long storeId, String reason) {
        for (StoreVaultBreakGlass grant : breakGlassRepository.findByStoreIdAndRevokedAtIsNullAndExpiresAtAfter(storeId, Instant.now())) {
            grant.setRevokedAt(Instant.now());
            breakGlassRepository.save(grant);
        }
        log.debug("Closed support grants for store {}: {}", storeId, reason);
    }

    private void expireDueGrants() {
        Instant now = Instant.now();
        for (StoreVaultBreakGlass grant : breakGlassRepository.findByRevokedAtIsNullAndExpiresAtBefore(now)) {
            expireGrant(grant);
        }
    }

    private void expireGrant(StoreVaultBreakGlass grant) {
        if (grant.getRevokedAt() != null) {
            return;
        }
        grant.setRevokedAt(Instant.now());
        breakGlassRepository.save(grant);
        if (grant.getRedeemedAt() != null) {
            unlockCache.evict(grant.getStoreId());
            vaultRepository.findById(grant.getStoreId()).ifPresent(row -> {
                row.setRotationRequired(true);
                row.setRotationReason("BREAK_GLASS");
                vaultRepository.save(row);
            });
            auditService.record(grant.getStoreId(), "BREAK_GLASS_EXPIRE", "Support grant expired; key rotation required");
        }
    }

    static String newVaultKey() {
        return newPrefixedKey("CSVK");
    }

    static String newPrefixedKey(String prefix) {
        byte[] raw = AesGcm.randomKey();
        String body = Base64.getEncoder().withoutPadding().encodeToString(raw);
        StringBuilder grouped = new StringBuilder(prefix);
        for (int i = 0; i < body.length(); i += 4) {
            grouped.append('-').append(body, i, Math.min(i + 4, body.length()));
        }
        return grouped.toString();
    }

    static String hashCode(String value) {
        return HexFormat.of().formatHex(DataKek.sha256("store-vault-code|" + normalize(value)));
    }

    static byte[] derive(String vaultKey, byte[] salt, int iterations) {
        try {
            KeySpec spec = new PBEKeySpec(normalize(vaultKey).toCharArray(), salt, iterations, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to derive store vault key", ex);
        }
    }

    static String normalize(String vaultKey) {
        if (vaultKey == null) {
            return "";
        }
        return vaultKey.trim().replace(" ", "").replace("-", "");
    }

    private record FailureWindow(int count, Instant startedAt) {}
}
