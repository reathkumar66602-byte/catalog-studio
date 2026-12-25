package com.catalogstudio.wholesale.crypto;

import com.catalogstudio.common.crypto.AesGcm;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.storage.StorageService;
import com.catalogstudio.wholesale.dto.StoreVaultSetupResponse;
import com.catalogstudio.wholesale.dto.StoreVaultStatusResponse;
import com.catalogstudio.wholesale.entity.StoreVaultKey;
import com.catalogstudio.wholesale.entity.WholesaleOrder;
import com.catalogstudio.wholesale.entity.WholesaleOrderItem;
import com.catalogstudio.wholesale.repository.StoreVaultKeyRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderItemRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import com.catalogstudio.wholesale.service.StoreWorkspace;
import com.catalogstudio.wholesale.service.StoreWorkspaceService;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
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
    private static final int MAX_FAILURES = 8;
    private static final long FAILURE_WINDOW_SECONDS = 15 * 60;
    private static final String PDF_PREFIX = "vaultpdf:v1:";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StoreVaultKeyRepository vaultRepository;
    private final WholesaleOrderRepository orderRepository;
    private final WholesaleOrderItemRepository itemRepository;
    private final StoreWorkspaceService workspaceService;
    private final StorageService storageService;

    private final ConcurrentHashMap<Long, UnlockSession> unlocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, FailureWindow> failures = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Boolean> sealingCache = new ConcurrentHashMap<>();
    private final ThreadLocal<Boolean> rewrapping = ThreadLocal.withInitial(() -> false);

    public boolean rewrapping() {
        return Boolean.TRUE.equals(rewrapping.get());
    }

    public static ApiException locked() {
        return new ApiException(
                HttpStatus.LOCKED,
                "Bill totals are locked. Open Settings, then Data security, and enter the store bill key.",
                "STORE_VAULT_LOCKED");
    }

    @Transactional(readOnly = true)
    public StoreVaultStatusResponse status(Long userId) {
        return workspaceService.findWorkspace(userId)
                .map(this::statusOf)
                .orElseGet(() -> new StoreVaultStatusResponse(
                        false, false, false, false, false, 0, 0, false,
                        "Create a store to turn on the owner bill key."));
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
        row.setCreatedAt(existing == null ? Instant.now() : existing.getCreatedAt());
        row.setConfirmedAt(null);
        vaultRepository.save(row);
        sealingCache.put(storeId, false);
        remember(storeId, dek);
        return new StoreVaultSetupResponse(
                vaultKey,
                "Save this key offline now. Catalog Studio cannot show it again. Bills stay readable until you confirm the key.");
    }

    @Transactional
    public StoreVaultStatusResponse confirm(Long userId, String vaultKey) {
        StoreWorkspace workspace = requireOwner(userId);
        Long storeId = workspace.store().getId();
        StoreVaultKey row = vaultRepository.findById(storeId)
                .orElseThrow(() -> ApiException.badRequest("Create the store bill key first."));
        byte[] dek = unwrapOrReject(storeId, row, vaultKey);
        remember(storeId, dek);
        row.setSealingEnabled(true);
        row.setConfirmedAt(Instant.now());
        vaultRepository.save(row);
        sealingCache.put(storeId, true);
        sealPending(storeId);
        return statusOf(workspace);
    }

    @Transactional
    public StoreVaultStatusResponse unlock(Long userId, String vaultKey) {
        StoreWorkspace workspace = workspaceService.requireVisible(userId, StorePermission.BILL_READ);
        Long storeId = workspace.store().getId();
        StoreVaultKey row = vaultRepository.findById(storeId)
                .orElseThrow(() -> ApiException.badRequest("This store has not created a bill key yet."));
        byte[] dek = unwrapOrReject(storeId, row, vaultKey);
        remember(storeId, dek);
        if (row.isSealingEnabled()) {
            sealPending(storeId);
        }
        return statusOf(workspace);
    }

    @Transactional(readOnly = true)
    public StoreVaultStatusResponse lock(Long userId) {
        StoreWorkspace workspace = workspaceService.requireVisible(userId, StorePermission.BILL_READ);
        unlocks.remove(workspace.store().getId());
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
        byte[] oldDek = unwrapOrReject(storeId, row, currentKey);
        remember(storeId, oldDek);
        String nextKey = StringUtils.hasText(newKey) ? newKey.trim() : newVaultKey();
        if (normalize(nextKey).equals(normalize(currentKey))) {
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
        vaultRepository.save(row);
        remember(storeId, newDek);
        return new StoreVaultSetupResponse(
                nextKey,
                "Save the new key offline. The old key no longer opens these bills. Share the new key only with staff who must open bills.");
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
        if (storeId == null) {
            return null;
        }
        UnlockSession session = unlocks.get(storeId);
        if (session == null) {
            return null;
        }
        if (session.expiresAt().isBefore(Instant.now())) {
            unlocks.remove(storeId, session);
            return null;
        }
        return session.dek();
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
            // New bills while locked stay readable until the next unlock, then they are sealed.
            return pdf;
        }
        byte[] packed = AesGcm.encrypt(dek, pdf);
        byte[] prefix = PDF_PREFIX.getBytes(StandardCharsets.US_ASCII);
        byte[] out = new byte[prefix.length + packed.length];
        System.arraycopy(prefix, 0, out, 0, prefix.length);
        System.arraycopy(packed, 0, out, prefix.length, packed.length);
        return out;
    }

    public byte[] revealPdf(Long storeId, byte[] stored) {
        if (!vaultPdf(stored)) {
            return stored;
        }
        byte[] dek = requireDek(storeId);
        byte[] prefix = PDF_PREFIX.getBytes(StandardCharsets.US_ASCII);
        byte[] packed = new byte[stored.length - prefix.length];
        System.arraycopy(stored, prefix.length, packed, 0, packed.length);
        return AesGcm.decrypt(dek, packed);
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
        if (!StringUtils.hasText(order.storedBillAmountsEnc())) {
            return order.getBillPdfUrl();
        }
        String role = buyerView ? "buyer" : "supplier";
        return "/api/v1/wholesale/" + role + "/orders/" + order.getUuid() + "/bill.pdf";
    }

    private StoreVaultStatusResponse statusOf(StoreWorkspace workspace) {
        Long storeId = workspace.store().getId();
        StoreVaultKey row = vaultRepository.findById(storeId).orElse(null);
        long sealed = orderRepository.countByStoreIdAndBillAmountsEncIsNotNull(storeId);
        long pending = orderRepository.countByStoreIdAndBillAmountsEncIsNull(storeId);
        boolean unlocked = unlocked(storeId);
        boolean numericCleared = sealed > 0 && orderRepository.countSealedWithClearedTotals(storeId) == sealed;
        String hint;
        if (row == null) {
            hint = "Bills are still readable by Catalog Studio servers. Create a store bill key to lock totals.";
        } else if (!row.isSealingEnabled()) {
            hint = "Key created. Confirm it to seal bill totals. Until then bills stay readable so nothing breaks.";
        } else if (!unlocked) {
            hint = "Bill totals are sealed. Catalog Studio cannot read rupee amounts until someone enters the store key.";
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
                hint);
    }

    private void sealPending(Long storeId) {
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
    }

    private void reencryptAll(Long storeId, byte[] oldDek, byte[] newDek) {
        remember(storeId, oldDek);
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
            byte[] plain = vaultPdf(stored) ? AesGcm.decrypt(dekIfUnlocked(order.getStoreId()), stripPdf(stored)) : stored;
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
        byte[] prefix = PDF_PREFIX.getBytes(StandardCharsets.US_ASCII);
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

    private void remember(Long storeId, byte[] dek) {
        unlocks.put(storeId, new UnlockSession(dek, Instant.now().plusSeconds(UNLOCK_TTL_SECONDS)));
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

    static String newVaultKey() {
        byte[] raw = AesGcm.randomKey();
        String body = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        StringBuilder grouped = new StringBuilder("CSVK");
        for (int i = 0; i < body.length(); i += 4) {
            grouped.append('-').append(body, i, Math.min(i + 4, body.length()));
        }
        return grouped.toString();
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

    private record UnlockSession(byte[] dek, Instant expiresAt) {}

    private record FailureWindow(int count, Instant startedAt) {}
}
