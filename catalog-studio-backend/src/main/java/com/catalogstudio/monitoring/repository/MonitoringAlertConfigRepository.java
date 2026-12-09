package com.catalogstudio.monitoring.repository;

import com.catalogstudio.monitoring.entity.MonitoringAlertConfig;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonitoringAlertConfigRepository extends JpaRepository<MonitoringAlertConfig, Integer> {
}
