package com.catalogstudio.promocampaign.repository;

import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.PaymentStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignPayment;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromoCampaignPaymentRepository extends JpaRepository<PromoCampaignPayment, Long> {

    Optional<PromoCampaignPayment> findByOrderId(String orderId);

    Optional<PromoCampaignPayment> findByUuid(UUID uuid);

    List<PromoCampaignPayment> findByRequest_IdOrderByCreatedAtDesc(Long requestId);

    Optional<PromoCampaignPayment> findFirstByRequest_IdAndStatusInOrderByCreatedAtDesc(
            Long requestId, List<PaymentStatus> statuses);

    List<PromoCampaignPayment> findByRequest_Requester_IdAndStatusInOrderByCreatedAtDesc(
            Long requesterId, Collection<PaymentStatus> statuses);
}
