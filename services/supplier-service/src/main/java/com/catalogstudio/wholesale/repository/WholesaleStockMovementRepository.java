package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.WholesaleStockMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WholesaleStockMovementRepository extends JpaRepository<WholesaleStockMovement, Long> {

    Page<WholesaleStockMovement> findByStoreIdOrderByCreatedAtDesc(Long storeId, Pageable pageable);

    Page<WholesaleStockMovement> findByStoreIdAndVariantIdOrderByCreatedAtDesc(
            Long storeId, Long variantId, Pageable pageable);
}
