package com.catalogstudio.monitoring.repository;

import com.catalogstudio.monitoring.entity.ServiceIncidentLog;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceIncidentLogRepository extends JpaRepository<ServiceIncidentLog, Long> {

    Page<ServiceIncidentLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<ServiceIncidentLog> findByEventTypeOrderByCreatedAtDesc(String eventType, Pageable pageable);

    long countByResolvedFalseAndEventTypeIn(java.util.Collection<String> eventTypes);

    long countByEventTypeAndCreatedAtAfter(String eventType, Instant after);
}
