package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.WholesaleStoreSeatRequest;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WholesaleStoreSeatRequestRepository extends JpaRepository<WholesaleStoreSeatRequest, Long> {

    Optional<WholesaleStoreSeatRequest> findByUuid(UUID uuid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from WholesaleStoreSeatRequest r where r.uuid = :uuid")
    Optional<WholesaleStoreSeatRequest> lockByUuid(@Param("uuid") UUID uuid);

    Optional<WholesaleStoreSeatRequest> findFirstByStoreIdAndStatusInOrderByCreatedAtDesc(
            Long storeId, Collection<WholesaleStoreSeatRequest.Status> statuses);

    List<WholesaleStoreSeatRequest> findByStoreIdOrderByCreatedAtDesc(Long storeId);

    Page<WholesaleStoreSeatRequest> findByStatus(WholesaleStoreSeatRequest.Status status, Pageable pageable);

    Page<WholesaleStoreSeatRequest> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<WholesaleStoreSeatRequest> findByStatusAndPaymentExpiresAtBefore(
            WholesaleStoreSeatRequest.Status status, Instant expiresAt);
}
