package com.catalogstudio.interest.repository;

import com.catalogstudio.interest.entity.InterestCategory;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterestCategoryRepository extends JpaRepository<InterestCategory, Long> {

    @EntityGraph(attributePaths = "parent")
    List<InterestCategory> findByActiveTrueOrderBySortOrderAscNameAsc();

    List<InterestCategory> findByUuidInAndActiveTrue(Collection<UUID> uuids);

    boolean existsByCodeIgnoreCase(String code);
}
