package com.catalogstudio.geo.repository;

import com.catalogstudio.geo.entity.GeoCity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GeoCityRepository extends JpaRepository<GeoCity, Long> {

    @Query("""
            select c from GeoCity c
            join fetch c.state s
            where c.active = true
              and s.active = true
            order by s.sortOrder asc, s.name asc, c.sortOrder asc, c.name asc
            """)
    List<GeoCity> findAllActive();

    @Query("""
            select c from GeoCity c
            join fetch c.state s
            where c.active = true
              and s.active = true
              and s.id in :stateIds
            order by s.sortOrder asc, s.name asc, c.sortOrder asc, c.name asc
            """)
    List<GeoCity> findActiveByStateIds(@Param("stateIds") Collection<Long> stateIds);

    @Query("""
            select c from GeoCity c
            join fetch c.state s
            where c.active = true
              and s.active = true
              and lower(s.name) in :stateNames
            order by s.sortOrder asc, s.name asc, c.sortOrder asc, c.name asc
            """)
    List<GeoCity> findActiveByStateNames(@Param("stateNames") Collection<String> stateNames);
}
