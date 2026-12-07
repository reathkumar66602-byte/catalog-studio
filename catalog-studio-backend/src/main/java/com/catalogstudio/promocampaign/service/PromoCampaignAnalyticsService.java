package com.catalogstudio.promocampaign.service;

import com.catalogstudio.promocampaign.dto.PromoCampaignAnalyticsResponse;
import com.catalogstudio.promocampaign.entity.PromoCampaignDeliveryLog;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.Channel;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.RequestStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignRecipient;
import com.catalogstudio.promocampaign.entity.PromoCampaignRequest;
import com.catalogstudio.promocampaign.repository.PromoCampaignDeliveryLogRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignRecipientRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignRequestRepository;
import com.catalogstudio.security.SecurityUtils;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PromoCampaignAnalyticsService {

    private final PromoCampaignRequestRepository requestRepository;
    private final PromoCampaignRecipientRepository recipientRepository;
    private final PromoCampaignDeliveryLogRepository deliveryLogRepository;

    @Transactional(readOnly = true)
    public PromoCampaignAnalyticsResponse mine() {
        Long userId = SecurityUtils.currentUserId();
        List<PromoCampaignRequest> mine = requestRepository.findByRequester_IdOrderByCreatedAtDesc(userId);
        return summarize(mine);
    }

    @Transactional(readOnly = true)
    public PromoCampaignAnalyticsResponse adminOverview() {
        return summarize(requestRepository.findTop100ByOrderByCreatedAtDesc());
    }

    private PromoCampaignAnalyticsResponse summarize(List<PromoCampaignRequest> campaigns) {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        BigDecimal spend = BigDecimal.ZERO.setScale(2);
        long draft = 0;
        long pending = 0;
        long running = 0;
        long completed = 0;
        long failed = 0;
        long recipients = 0;
        long sent = 0;
        long failedRecipients = 0;
        long partial = 0;
        long deliveryAccepted = 0;
        long deliveryFailed = 0;
        Map<String, Long> byChannel = new LinkedHashMap<>();
        for (Channel channel : Channel.values()) {
            byChannel.put(channel.name(), 0L);
        }

        for (PromoCampaignRequest request : campaigns) {
            byStatus.merge(request.getStatus().name(), 1L, Long::sum);
            if (request.getStatus() == RequestStatus.DRAFT) {
                draft++;
            } else if (request.getStatus() == RequestStatus.PENDING_APPROVAL
                    || request.getStatus() == RequestStatus.CHANGES_REQUESTED) {
                pending++;
            } else if (request.getStatus() == RequestStatus.RUNNING
                    || request.getStatus() == RequestStatus.SCHEDULED) {
                running++;
            } else if (request.getStatus() == RequestStatus.COMPLETED) {
                completed++;
            } else if (request.getStatus() == RequestStatus.FAILED) {
                failed++;
            }
            if (request.getPayableInr() != null
                    && (request.getStatus() == RequestStatus.PAID
                    || request.getStatus() == RequestStatus.SCHEDULED
                    || request.getStatus() == RequestStatus.RUNNING
                    || request.getStatus() == RequestStatus.COMPLETED)) {
                spend = spend.add(request.getPayableInr());
            }

            Long requestId = request.getId();
            recipients += recipientRepository.countByRequest_Id(requestId);
            sent += recipientRepository.countByRequest_IdAndStatus(requestId, PromoCampaignRecipient.Status.SENT);
            failedRecipients += recipientRepository.countByRequest_IdAndStatus(
                    requestId, PromoCampaignRecipient.Status.FAILED);
            partial += recipientRepository.countByRequest_IdAndStatus(
                    requestId, PromoCampaignRecipient.Status.PARTIAL);

            for (PromoCampaignDeliveryLog log : deliveryLogRepository.findByRecipient_Request_Id(requestId)) {
                if (log.getStatus() == PromoCampaignDeliveryLog.Status.ACCEPTED
                        || log.getStatus() == PromoCampaignDeliveryLog.Status.DELIVERED
                        || log.getStatus() == PromoCampaignDeliveryLog.Status.SUBMITTED) {
                    deliveryAccepted++;
                } else if (log.getStatus() == PromoCampaignDeliveryLog.Status.FAILED
                        || log.getStatus() == PromoCampaignDeliveryLog.Status.BOUNCED) {
                    deliveryFailed++;
                }
                byChannel.merge(log.getChannel().name(), 1L, Long::sum);
            }
        }

        return new PromoCampaignAnalyticsResponse(
                campaigns.size(),
                draft,
                pending,
                running,
                completed,
                failed,
                spend,
                recipients,
                sent,
                failedRecipients,
                partial,
                deliveryAccepted,
                deliveryFailed,
                byStatus,
                byChannel
        );
    }
}
