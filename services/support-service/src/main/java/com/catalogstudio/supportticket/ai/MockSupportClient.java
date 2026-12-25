package com.catalogstudio.supportticket.ai;

import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class MockSupportClient implements SupportAiClient {

    @Override
    public AiReply reply(String locale, List<ChatTurn> history, String userMessage, String kbContext) {
        AiReply guided = SupportProductGuide.reply(locale, userMessage);
        if (guided != null) {
            return guided;
        }
        return AiReply.escalate(SupportAiPrompts.escalateMessage(locale));
    }
}
