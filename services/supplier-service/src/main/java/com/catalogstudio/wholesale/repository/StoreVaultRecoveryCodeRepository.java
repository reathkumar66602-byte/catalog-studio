package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.StoreVaultRecoveryCode;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

public interface StoreVaultRecoveryCodeRepository extends JpaRepository<StoreVaultRecoveryCode, Long> {

    List<StoreVaultRecoveryCode> findByStoreIdAndUsedAtIsNull(Long storeId);

    long countByStoreIdAndUsedAtIsNull(Long storeId);

    @Modifying
    @Transactional
    void deleteByStoreId(Long storeId);
}
