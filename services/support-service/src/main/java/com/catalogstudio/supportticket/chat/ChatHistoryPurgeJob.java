package com.catalogstudio.supportticket.chat;

import com.catalogstudio.supportticket.repository.SupportChatMessageRepository;
import com.catalogstudio.supportticket.repository.SupportChatSessionRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Automatically purges user AI support chat history older than the configured retention period
 * (default: 7 days) to keep support_chat_messages and support_chat_sessions lean and privacy-safe.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatHistoryPurgeJob {

    private final SupportChatMessageRepository messageRepository;
    private final SupportChatSessionRepository sessionRepository;

    @Value("${catalogstudio.support.chat.retention-days:7}")
    private int retentionDays;

    @Scheduled(cron = "${catalogstudio.support.chat.purge-cron:0 30 3 * * *}")
    @Transactional
    public void purgeExpiredChatHistory() {
        int days = Math.max(1, retentionDays);
        Instant cutoff = Instant.now().minus(days, ChronoUnit.DAYS);
        int deletedByAge = messageRepository.deleteMessagesOlderThan(cutoff);
        int deletedForOldSessions = messageRepository.deleteMessagesForSessionsOlderThan(cutoff);
        int deletedSessions = sessionRepository.deleteSessionsOlderThan(cutoff);
        if (deletedByAge > 0 || deletedForOldSessions > 0 || deletedSessions > 0) {
            log.info(
                    "Purged support AI chat history older than {} days (cutoff={}): messages={}, sessionMessages={}, sessions={}",
                    days, cutoff, deletedByAge, deletedForOldSessions, deletedSessions);
        }
    }
}
