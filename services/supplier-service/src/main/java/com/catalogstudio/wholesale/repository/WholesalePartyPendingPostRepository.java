package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.WholesalePartyPendingPost;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WholesalePartyPendingPostRepository extends JpaRepository<WholesalePartyPendingPost, Long> {

    List<WholesalePartyPendingPost> findByStoreIdAndAppliedAtIsNullOrderByIdAsc(Long storeId);
}
