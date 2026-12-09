package com.catalogstudio.geo.repository;

import com.catalogstudio.geo.entity.GeoState;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GeoStateRepository extends JpaRepository<GeoState, Long> {

    List<GeoState> findByActiveTrueAndCountryCodeOrderBySortOrderAscNameAsc(String countryCode);
}
