package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.WholesaleParty;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WholesalePartyRepository extends JpaRepository<WholesaleParty, Long> {

    List<WholesaleParty> findByStoreIdOrderByNameAsc(Long storeId);

    Optional<WholesaleParty> findByUuidAndStoreId(UUID uuid, Long storeId);

    Page<WholesaleParty> findByStoreIdAndPartyAmountsEncIsNull(Long storeId, Pageable pageable);

    Page<WholesaleParty> findByStoreId(Long storeId, Pageable pageable);

    long countByStoreIdAndPartyAmountsEncIsNull(Long storeId);
}
