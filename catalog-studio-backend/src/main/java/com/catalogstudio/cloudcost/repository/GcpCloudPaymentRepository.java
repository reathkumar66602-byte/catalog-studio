package com.catalogstudio.cloudcost.repository;

import com.catalogstudio.cloudcost.entity.GcpCloudPayment;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GcpCloudPaymentRepository extends JpaRepository<GcpCloudPayment, Long> {

    List<GcpCloudPayment> findAllByOrderByPaidOnDescIdDesc();

    @Query("select coalesce(sum(p.amount), 0) from GcpCloudPayment p")
    BigDecimal sumAmount();
}
