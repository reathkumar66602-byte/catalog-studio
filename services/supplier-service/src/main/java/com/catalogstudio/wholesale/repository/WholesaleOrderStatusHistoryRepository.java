package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.WholesaleOrderStatusHistory;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WholesaleOrderStatusHistoryRepository extends JpaRepository<WholesaleOrderStatusHistory, Long> {
    List<WholesaleOrderStatusHistory> findByOrderIdInOrderByCreatedAtAsc(Collection<Long> orderIds);
}
