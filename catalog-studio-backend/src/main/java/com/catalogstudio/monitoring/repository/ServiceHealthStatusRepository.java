package com.catalogstudio.monitoring.repository;

import com.catalogstudio.monitoring.entity.ServiceHealthStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceHealthStatusRepository extends JpaRepository<ServiceHealthStatus, Long> {

    Optional<ServiceHealthStatus> findByServiceName(String serviceName);

    List<ServiceHealthStatus> findAllByOrderByServiceNameAsc();
}
