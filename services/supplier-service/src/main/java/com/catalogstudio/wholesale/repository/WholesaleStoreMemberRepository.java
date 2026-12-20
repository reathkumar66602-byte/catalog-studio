package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.WholesaleStoreMember;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WholesaleStoreMemberRepository extends JpaRepository<WholesaleStoreMember, Long> {

    Optional<WholesaleStoreMember> findByUuid(UUID uuid);

    Optional<WholesaleStoreMember> findByStoreIdAndUserId(Long storeId, Long userId);

    List<WholesaleStoreMember> findByStoreIdOrderByCreatedAtAsc(Long storeId);

    @Query("""
            SELECT m FROM WholesaleStoreMember m
            WHERE m.userId = :userId
              AND m.status IN (
                  com.catalogstudio.wholesale.entity.WholesaleStoreMember.Status.ACTIVE,
                  com.catalogstudio.wholesale.entity.WholesaleStoreMember.Status.INVITED
              )
            """)
    List<WholesaleStoreMember> findUsableByUserId(@Param("userId") Long userId);

    boolean existsByStoreIdAndUserIdAndStatusIn(Long storeId, Long userId, Collection<WholesaleStoreMember.Status> statuses);

    long countByStoreIdAndRoleNotAndStatusIn(
            Long storeId,
            WholesaleStoreMember.Role role,
            Collection<WholesaleStoreMember.Status> statuses);
}
