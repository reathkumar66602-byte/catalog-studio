package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.WholesaleStoreSeatGrant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WholesaleStoreSeatGrantRepository extends JpaRepository<WholesaleStoreSeatGrant, Long> {

    boolean existsByOrderId(String orderId);
}
