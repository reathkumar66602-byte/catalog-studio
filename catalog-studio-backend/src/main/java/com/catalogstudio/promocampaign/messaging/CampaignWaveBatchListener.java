package com.catalogstudio.promocampaign.messaging;

import com.catalogstudio.promocampaign.service.PromoCampaignLodgeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnClass(name = "org.springframework.amqp.rabbit.core.RabbitTemplate")
@ConditionalOnProperty(name = "catalogstudio.messaging.enabled", havingValue = "true")
public class CampaignWaveBatchListener {

    private final PromoCampaignLodgeService lodgeService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = CampaignDispatchQueues.WAVE_BATCH_QUEUE)
    public void onBatch(Object payload) {
        CampaignWaveBatchMessage message = coerce(payload);
        if (message == null || message.userIds() == null || message.userIds().isEmpty()) {
            return;
        }
        try {
            lodgeService.processQueuedBatch(
                    message.scheduleId(),
                    message.userIds(),
                    message.finalBatch(),
                    message.attempt());
        } catch (RuntimeException ex) {
            log.error("Campaign wave batch failed schedule={} batch={}: {}",
                    message.scheduleId(), message.batchIndex(), ex.toString());
            throw ex; // let container retry / DLQ
        }
    }

    @SuppressWarnings("unchecked")
    private CampaignWaveBatchMessage coerce(Object payload) {
        if (payload instanceof CampaignWaveBatchMessage typed) {
            return typed;
        }
        if (payload instanceof Map<?, ?> map) {
            try {
                return objectMapper.convertValue(map, CampaignWaveBatchMessage.class);
            } catch (IllegalArgumentException ex) {
                Object scheduleId = map.get("scheduleId");
                Object userIds = map.get("userIds");
                if (scheduleId != null && userIds instanceof List<?> list) {
                    List<Long> ids = list.stream()
                            .map(v -> v instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(v)))
                            .toList();
                    boolean finalBatch = Boolean.TRUE.equals(map.get("finalBatch"));
                    int batchIndex = map.get("batchIndex") instanceof Number n ? n.intValue() : 0;
                    int waveIndex = map.get("waveIndex") instanceof Number n ? n.intValue() : 0;
                    int attempt = map.get("attempt") instanceof Number n ? n.intValue() : 1;
                    UUID requestUuid = map.get("requestId") == null ? null : UUID.fromString(String.valueOf(map.get("requestId")));
                    return new CampaignWaveBatchMessage(
                            requestUuid,
                            UUID.fromString(String.valueOf(scheduleId)),
                            waveIndex,
                            batchIndex,
                            finalBatch,
                            ids,
                            attempt);
                }
                log.warn("Could not coerce campaign batch map: {}", ex.toString());
            }
        }
        log.debug("Ignoring campaign queue payload {}", payload == null ? null : payload.getClass().getName());
        return null;
    }
}
