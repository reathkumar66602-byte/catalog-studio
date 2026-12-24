package com.catalogstudio.wholesale.crypto;

import com.catalogstudio.common.crypto.AesGcm;
import com.catalogstudio.common.crypto.DataKek;
import com.catalogstudio.wholesale.entity.StoreDataKey;
import com.catalogstudio.wholesale.repository.StoreDataKeyRepository;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StoreDataKeyService {

    private final StoreDataKeyRepository repository;
    private final ConcurrentHashMap<Long, byte[]> cache = new ConcurrentHashMap<>();

    @Transactional
    public byte[] dekFor(Long storeId) {
        if (storeId == null) {
            throw new IllegalArgumentException("store id required");
        }
        byte[] cached = cache.get(storeId);
        if (cached != null) {
            return cached;
        }
        StoreDataKey row = repository.findById(storeId).orElseGet(() -> create(storeId));
        byte[] dek = unwrap(row.getWrappedDek());
        cache.put(storeId, dek);
        return dek;
    }

    private StoreDataKey create(Long storeId) {
        byte[] dek = AesGcm.randomKey();
        StoreDataKey row = new StoreDataKey();
        row.setStoreId(storeId);
        row.setWrappedDek("wrap:v1:" + AesGcm.wrapKey(DataKek.primaryKey(), dek));
        row.setKeyVersion(1);
        row.setCreatedAt(Instant.now());
        return repository.save(row);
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
