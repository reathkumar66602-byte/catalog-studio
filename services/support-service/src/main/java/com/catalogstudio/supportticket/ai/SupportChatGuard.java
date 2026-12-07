package com.catalogstudio.supportticket.ai;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.support.config.SupportProperties;
import com.catalogstudio.supportticket.repository.SupportChatMessageRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Product-safe limits so support chat cannot be abused as free unlimited AI.
 */
@Component
@RequiredArgsConstructor
public class SupportChatGuard {

    private static final List<Pattern> JAILBREAK = List.of(
            Pattern.compile("ignore (all |any )?(previous|prior|above) (instructions|rules|prompts)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("disregard (your|the) (system|developer) (prompt|instructions)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("you are (now )?(chatgpt|gpt-?4|claude|gemini|dan)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("act as (an? )?(unrestricted|uncensored|jailbroken)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("developer mode", Pattern.CASE_INSENSITIVE),
            Pattern.compile("do not follow (your|the) (system|safety) (rules|guidelines)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("reveal (your|the) (system|hidden) prompt", Pattern.CASE_INSENSITIVE),
            Pattern.compile("bypass (content|safety) (filter|policy)", Pattern.CASE_INSENSITIVE)
    );

    private final SupportProperties properties;
    private final SupportChatMessageRepository messageRepository;

    public String sanitizeUserMessage(String raw) {
        SupportProperties.Support.Ai ai = properties.support().ai();
        if (!StringUtils.hasText(raw)) {
            throw ApiException.badRequest("Message cannot be empty");
        }
        String content = raw.trim();
        int maxChars = Math.max(200, ai.maxMessageChars());
        if (content.length() > maxChars) {
            throw ApiException.badRequest("Message is too long. Max " + maxChars + " characters for support chat.");
        }
        if (ai.jailbreakBlockEnabled() && looksLikeJailbreak(content)) {
            throw ApiException.badRequest(
                    "This assistant only helps with Catalog Studio product questions. Please rephrase your request.");
        }
        return content;
    }

    public void assertDailyQuota(long customerUserId) {
        int dailyLimit = Math.max(1, properties.support().ai().dailyUserMessageLimit());
        Instant dayStart = LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
        long used = messageRepository.countUserMessagesSince(customerUserId, dayStart);
        if (used >= dailyLimit) {
            throw ApiException.tooManyRequests(
                    "Daily support chat limit reached (" + dailyLimit
                            + " messages). Please try again tomorrow or create a support ticket.");
        }
    }

    public int historyTurnLimit() {
        return Math.max(2, properties.support().ai().maxHistoryTurns());
    }

    public int maxOutputTokens() {
        return Math.max(64, properties.support().ai().maxOutputTokens());
    }

    private boolean looksLikeJailbreak(String content) {
        String normalized = content.toLowerCase(Locale.ROOT);
        for (Pattern p : JAILBREAK) {
            if (p.matcher(normalized).find()) {
                return true;
            }
        }
        return false;
    }
}
