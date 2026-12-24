package com.catalogstudio.marketplace.crypto;

import com.catalogstudio.common.crypto.AesGcm;
import com.catalogstudio.common.crypto.DataKek;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Unwraps a seller DEK once and caches it. The wrapped key stays in the database. */
@Service
@RequiredArgsConstructor
public class SellerDataKeyService {

    private final SellerDataKeyRepository repository;
    private final ConcurrentHashMap<Long, byte[]> cache = new ConcurrentHashMap<>();

    @Transactional
    public byte[] dekFor(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("seller id required");
        }
        byte[] cached = cache.get(userId);
        if (cached != null) {
            return cached;
        }
        SellerDataKey row = repository.findById(userId).orElseGet(() -> create(userId));
        byte[] dek = unwrap(row.getWrappedDek());
        cache.put(userId, dek);
        return dek;
    }

    private SellerDataKey create(Long userId) {
        byte[] dek = AesGcm.randomKey();
        SellerDataKey row = new SellerDataKey();
        row.setUserId(userId);
        row.setWrappedDek(wrap(dek));
        row.setKeyVersion(1);
        row.setCreatedAt(Instant.now());
        return repository.save(row);
    }

    static String wrap(byte[] dek) {
        return "wrap:v1:" + AesGcm.wrapKey(DataKek.primaryKey(), dek);
    }

    static byte[] unwrap(String wrapped) {
        String payload = wrapped != null && wrapped.startsWith("wrap:v1:")
                ? wrapped.substring("wrap:v1:".length())
                : wrapped;
        try {
            return AesGcm.unwrapKey(DataKek.primaryKey(), payload);
        } catch (RuntimeException primaryFailed) {
            if (DataKek.dedicatedKeyConfigured()) {
                return AesGcm.unwrapKey(DataKek.legacyMarketplaceKey(), payload);
            }
            throw primaryFailed;
        }
    }
}
