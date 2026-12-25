package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.StoreVaultAudit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreVaultAuditRepository extends JpaRepository<StoreVaultAudit, Long> {

    Page<StoreVaultAudit> findByStoreIdOrderByCreatedAtDesc(Long storeId, Pageable pageable);
}
