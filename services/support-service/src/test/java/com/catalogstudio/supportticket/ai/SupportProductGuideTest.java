package com.catalogstudio.supportticket.ai;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SupportProductGuideTest {

    @Test
    void answersWhatIsTrendingEvenWithTypo() {
        SupportAiClient.AiReply reply = SupportProductGuide.reply("en", "what is treding product");
        assertNotNull(reply);
        assertTrue(reply.confident());
        assertFalse(reply.suggestTicket());
        assertTrue(reply.content().toLowerCase().contains("trending products"));
        assertTrue(reply.content().contains("/trending"));
    }

    @Test
    void answersLabelCropAnalysisCalculatorAndSecurity() {
        assertTrue(SupportProductGuide.reply("en", "How do I crop a Meesho shipping label?")
                .content().contains("Label tools"));
        assertTrue(SupportProductGuide.reply("en", "How does product anaysis work?")
                .content().contains("Product analysis"));
        assertTrue(SupportProductGuide.reply("en", "How do I use the profit calculator?")
                .content().toLowerCase().contains("profit calculator"));
        assertTrue(SupportProductGuide.reply("en", "which vault hashicorp?")
                .content().contains("does not use HashiCorp Vault"));
        assertTrue(SupportProductGuide.reply("en", "How do I turn on optional bill lock?")
                .content().contains("Paste the bill key to confirm"));
        assertTrue(SupportProductGuide.reply("en", "How do I rotate the store bill key?")
                .content().contains("Tap Rotate key"));
        assertTrue(SupportProductGuide.reply("hi", "बिल लॉक कैसे चालू करें?")
                .content().contains("बिल लॉक चालू करें"));
        assertTrue(SupportProductGuide.reply("en", "How do I download GST bills and GSTR-1?")
                .content().contains("GSTR-1"));
        assertTrue(SupportProductGuide.reply("en", "What is sales analytics?")
                .content().toLowerCase().contains("sales analytics"));
        assertTrue(SupportProductGuide.reply("en", "How does staff login work?")
                .content().contains("Store team"));
    }

    @Test
    void passwordQuestionIsAnsweredAndSharedSecretEscalates() {
        SupportAiClient.AiReply stored = SupportProductGuide.reply("en", "how is my password stored?");
        assertNotNull(stored);
        assertFalse(stored.suggestTicket());
        assertTrue(stored.content().contains("BCrypt"));

        SupportAiClient.AiReply shared = SupportProductGuide.reply("en", "my password is hunter2");
        assertNotNull(shared);
        assertTrue(shared.suggestTicket());
    }

    @Test
    void unknownQuestionStaysUnmatched() {
        assertTrue(SupportProductGuide.reply("en", "why is my printer making a noise") == null);
    }
}
