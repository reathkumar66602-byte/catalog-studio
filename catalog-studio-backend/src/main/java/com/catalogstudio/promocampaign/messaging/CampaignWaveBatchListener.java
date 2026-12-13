package com.catalogstudio.promocampaign.messaging;

import com.catalogstudio.promocampaign.service.PromoCampaignLodgeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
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
    public void onBatch(Message amqpMessage) {
        CampaignWaveBatchMessage message = coerce(amqpMessage);
        if (message == null || message.userIds() == null || message.userIds().isEmpty()) {
            log.warn("Campaign wave batch ignored: empty or unreadable payload");
            return;
        }
        try {
            log.info("Campaign wave batch received schedule={} batch={} size={} final={}",
                    message.scheduleId(), message.batchIndex(), message.userIds().size(), message.finalBatch());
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

    private CampaignWaveBatchMessage coerce(Message amqpMessage) {
        if (amqpMessage == null || amqpMessage.getBody() == null || amqpMessage.getBody().length == 0) {
            return null;
        }
        byte[] body = amqpMessage.getBody();
        try {
            return objectMapper.readValue(body, CampaignWaveBatchMessage.class);
        } catch (Exception primary) {
            // Fallback: some publishers wrap the payload or use Map-shaped JSON
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = objectMapper.readValue(body, Map.class);
                return fromMap(map);
            } catch (Exception secondary) {
                log.warn("Could not parse campaign batch body ({} bytes): {} / sample={}",
                        body.length,
                        primary.toString(),
                        new String(body, 0, Math.min(body.length, 200), StandardCharsets.UTF_8));
                return null;
            }
        }
    }

    private static CampaignWaveBatchMessage fromMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        Object scheduleId = map.get("scheduleId");
        Object userIds = map.get("userIds");
        if (scheduleId == null || !(userIds instanceof List<?> list)) {
            return null;
        }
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
}
