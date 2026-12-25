package com.catalogstudio.wholesale.crypto;

import com.catalogstudio.common.crypto.AesGcm;
import com.catalogstudio.common.crypto.DataKek;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Shared unlock cache. The bill DEK is wrapped with the platform data key before
 * it is stored in Redis, so a restart or a second supplier instance can keep the
 * owner-approved unlock window without writing the raw DEK.
 */
@Slf4j
@Component
public class StoreVaultUnlockCache {

    private static final String KEY_PREFIX = "cs:vault:unlock:";

    private final ObjectProvider<StringRedisTemplate> redisProvider;
    private final ConcurrentHashMap<Long, UnlockSession> local = new ConcurrentHashMap<>();

    public StoreVaultUnlockCache(ObjectProvider<StringRedisTemplate> redisProvider) {
        this.redisProvider = redisProvider;
    }

    public void put(Long storeId, byte[] dek, Instant expiresAt) {
        if (storeId == null || dek == null || expiresAt == null) {
            return;
        }
        local.put(storeId, new UnlockSession(dek, expiresAt));
        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis == null) {
            return;
        }
        long ttlSeconds = Duration.between(Instant.now(), expiresAt).getSeconds();
        if (ttlSeconds <= 0) {
            evict(storeId);
            return;
        }
        try {
            String wrapped = AesGcm.wrapKey(DataKek.primaryKey(), dek);
            redis.opsForValue().set(
                    KEY_PREFIX + storeId,
                    expiresAt.getEpochSecond() + "|" + wrapped,
                    Duration.ofSeconds(ttlSeconds));
        } catch (RuntimeException ex) {
            log.warn("Vault unlock cache put failed for store {}: {}", storeId, ex.toString());
        }
    }

    public byte[] get(Long storeId) {
        if (storeId == null) {
            return null;
        }
        UnlockSession session = local.get(storeId);
        if (session != null) {
            if (session.expiresAt().isAfter(Instant.now())) {
                return session.dek();
            }
            local.remove(storeId, session);
        }
        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis == null) {
            return null;
        }
        try {
            String raw = redis.opsForValue().get(KEY_PREFIX + storeId);
            if (!StringUtils.hasText(raw)) {
                return null;
            }
            int split = raw.indexOf('|');
            if (split <= 0) {
                return null;
            }
            Instant expiresAt = Instant.ofEpochSecond(Long.parseLong(raw.substring(0, split)));
            if (!expiresAt.isAfter(Instant.now())) {
                evict(storeId);
                return null;
            }
            byte[] dek = AesGcm.unwrapKey(DataKek.primaryKey(), raw.substring(split + 1));
            local.put(storeId, new UnlockSession(dek, expiresAt));
            return dek;
        } catch (RuntimeException ex) {
            log.warn("Vault unlock cache get failed for store {}: {}", storeId, ex.toString());
            return null;
        }
    }

    public void evict(Long storeId) {
        if (storeId == null) {
            return;
        }
        local.remove(storeId);
        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis == null) {
            return;
        }
        try {
            redis.delete(KEY_PREFIX + storeId);
        } catch (RuntimeException ex) {
            log.warn("Vault unlock cache evict failed for store {}: {}", storeId, ex.toString());
        }
    }

    public boolean sharedCacheAvailable() {
        return redisProvider.getIfAvailable() != null;
    }

    private record UnlockSession(byte[] dek, Instant expiresAt) {}
}
