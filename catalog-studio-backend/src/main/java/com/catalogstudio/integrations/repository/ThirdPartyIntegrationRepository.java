package com.catalogstudio.integrations.repository;

import com.catalogstudio.integrations.entity.ThirdPartyIntegration;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ThirdPartyIntegrationRepository extends JpaRepository<ThirdPartyIntegration, Long> {

    List<ThirdPartyIntegration> findByActiveTrueOrderBySortOrderAscDisplayNameAsc();

    Optional<ThirdPartyIntegration> findByServiceKeyAndActiveTrue(String serviceKey);
}
