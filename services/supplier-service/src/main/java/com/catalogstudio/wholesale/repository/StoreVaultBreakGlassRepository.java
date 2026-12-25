package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.StoreVaultBreakGlass;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreVaultBreakGlassRepository extends JpaRepository<StoreVaultBreakGlass, Long> {

    Optional<StoreVaultBreakGlass> findByGrantHash(String grantHash);

    List<StoreVaultBreakGlass> findByStoreIdAndRevokedAtIsNullAndExpiresAtAfter(Long storeId, Instant now);

    List<StoreVaultBreakGlass> findByStoreIdAndRevokedAtIsNullAndExpiresAtBefore(Long storeId, Instant now);

    List<StoreVaultBreakGlass> findByRevokedAtIsNullAndExpiresAtBefore(Instant now);
}
