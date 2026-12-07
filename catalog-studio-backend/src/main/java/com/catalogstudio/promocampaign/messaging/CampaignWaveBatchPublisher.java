package com.catalogstudio.promocampaign.messaging;

import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.stereotype.Component;

/**
 * Publishes wave batches when messaging is enabled. Dispatch falls back
 * to in-process streaming when RabbitTemplate is absent or messaging is off.
 */
@Slf4j
@Component
@ConditionalOnClass(RabbitTemplate.class)
public class CampaignWaveBatchPublisher {

    private final ObjectProvider<RabbitTemplate> rabbitTemplate;

    public CampaignWaveBatchPublisher(ObjectProvider<RabbitTemplate> rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public boolean enabled() {
        return rabbitTemplate.getIfAvailable() != null;
    }

    public void publish(
            UUID requestId,
            UUID scheduleId,
            int waveIndex,
            int batchIndex,
            boolean finalBatch,
            List<Long> userIds,
            int attempt
    ) {
        RabbitTemplate template = rabbitTemplate.getIfAvailable();
        if (template == null || userIds == null || userIds.isEmpty()) {
            return;
        }
        CampaignWaveBatchMessage message = new CampaignWaveBatchMessage(
                requestId, scheduleId, waveIndex, batchIndex, finalBatch, List.copyOf(userIds), attempt);
        template.convertAndSend(
                CampaignDispatchQueues.EXCHANGE,
                CampaignDispatchQueues.WAVE_BATCH_ROUTING_KEY,
                message);
        log.info("Published campaign wave batch schedule={} batch={} size={} final={}",
                scheduleId, batchIndex, userIds.size(), finalBatch);
    }
}
