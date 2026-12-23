package com.catalogstudio.storeseats.repository;

import com.catalogstudio.storeseats.entity.StoreSeatPayment;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreSeatPaymentRepository extends JpaRepository<StoreSeatPayment, Long> {

    Optional<StoreSeatPayment> findByOrderId(String orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from StoreSeatPayment p where p.orderId = :orderId")
    Optional<StoreSeatPayment> lockByOrderId(@Param("orderId") String orderId);

    List<StoreSeatPayment> findByRequestUuidOrderByCreatedAtDesc(UUID requestUuid);

    List<StoreSeatPayment> findByOwnerUserIdAndKindOrderByCreatedAtDesc(Long ownerUserId, StoreSeatPayment.Kind kind);

    List<StoreSeatPayment> findByStatusInAndExpiresAtBefore(
            java.util.Collection<StoreSeatPayment.Status> statuses, java.time.Instant expiresAt);
}
