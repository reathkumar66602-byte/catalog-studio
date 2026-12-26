package com.catalogstudio.supportticket.ai;

import com.catalogstudio.support.config.SupportProperties;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SupportAiClientResolver {

    private final SupportProperties properties;
    private final MockSupportClient mockSupportClient;
    private final OpenAiSupportClient openAiSupportClient;
    private final GeminiSupportClient geminiSupportClient;

    public boolean isExternalLlmConfigured() {
        String provider = properties.support().ai().providerKey();
        String apiKey = properties.support().ai().apiKey();
        return ("openai".equals(provider) || "gemini".equals(provider) || "google".equals(provider))
                && apiKey != null && !apiKey.isBlank();
    }

    public SupportAiClient.AiReply reply(
            String locale,
            List<SupportAiClient.ChatTurn> history,
            String userMessage,
            String kbContext) {
        String provider = properties.support().ai().providerKey();
        try {
            SupportAiClient client = switch (provider) {
                case "openai" -> openAiSupportClient;
                case "gemini", "google" -> geminiSupportClient;
                default -> mockSupportClient;
            };
            SupportAiClient.AiReply reply = client.reply(locale, history, userMessage, kbContext);
            if (reply == null || reply.content() == null || reply.content().isBlank()) {
                return fallbackProductReply(locale, history, userMessage, kbContext, provider, "empty reply");
            }
            if (!reply.confident()) {
                // Prefer a product mock answer over forcing a ticket when the LLM hedges.
                SupportAiClient.AiReply mock = mockSupportClient.reply(locale, history, userMessage, kbContext);
                if (mock != null && mock.confident() && mock.content() != null && !mock.content().isBlank()
                        && !mock.suggestTicket()) {
                    return mock;
                }
                return new SupportAiClient.AiReply(reply.content(), false, true);
            }
            return reply;
        } catch (Exception ex) {
            log.warn("Support AI provider {} failed: {}", provider, ex.toString());
            return fallbackProductReply(locale, history, userMessage, kbContext, provider, ex.toString());
        }
    }

    private SupportAiClient.AiReply fallbackProductReply(
            String locale,
            List<SupportAiClient.ChatTurn> history,
            String userMessage,
            String kbContext,
            String provider,
            String reason) {
        try {
            SupportAiClient.AiReply mock = mockSupportClient.reply(locale, history, userMessage, kbContext);
            if (mock != null && mock.content() != null && !mock.content().isBlank() && !mock.suggestTicket()) {
                log.info("Support AI fell back to product mock after {} failure: {}", provider, reason);
                return mock;
            }
        } catch (Exception mockEx) {
            log.warn("Support mock fallback failed: {}", mockEx.toString());
        }
        return SupportAiClient.AiReply.escalate(SupportAiPrompts.escalateMessage(locale));
    }
}
