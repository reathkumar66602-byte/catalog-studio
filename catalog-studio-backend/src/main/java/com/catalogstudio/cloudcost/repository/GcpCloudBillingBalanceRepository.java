package com.catalogstudio.cloudcost.repository;

import com.catalogstudio.cloudcost.entity.GcpCloudBillingBalance;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GcpCloudBillingBalanceRepository extends JpaRepository<GcpCloudBillingBalance, Integer> {
}
