package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.WholesalePartyEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WholesalePartyEntryRepository extends JpaRepository<WholesalePartyEntry, Long> {

    Page<WholesalePartyEntry> findByStoreIdAndPartyIdOrderByCreatedAtDesc(
            Long storeId, Long partyId, Pageable pageable);
}
