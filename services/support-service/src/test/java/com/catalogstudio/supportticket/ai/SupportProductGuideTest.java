package com.catalogstudio.supportticket.ai;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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
    void understandsHeavySpellingMistakesAcrossAllCoreFeeds() {
        // OMS
        SupportAiClient.AiReply oms = SupportProductGuide.reply("en", "what is osm how we use it benificary");
        assertNotNull(oms);
        assertFalse(oms.suggestTicket());
        assertTrue(oms.content().contains("Order Management System"));
        assertTrue(oms.content().contains("/orders"));

        // Manual Bill (must NOT misroute to Subscription Billing!)
        SupportAiClient.AiReply manualBill = SupportProductGuide.reply("en", "how to use manula bill what is benifit");
        assertNotNull(manualBill);
        assertFalse(manualBill.suggestTicket());
        assertTrue(manualBill.content().contains("Manual Bill"));
        assertTrue(manualBill.content().contains("/supplier/inventory"));

        SupportAiClient.AiReply manualBilling = SupportProductGuide.reply("en", "ofline manul biling kaise kare");
        assertNotNull(manualBilling);
        assertTrue(manualBilling.content().contains("Manual Bill"));

        // Store Create
        SupportAiClient.AiReply storeCreate = SupportProductGuide.reply("en", "how to stre crate benificary");
        assertNotNull(storeCreate);
        assertTrue(storeCreate.content().contains("Create Supplier Store"));
        assertTrue(storeCreate.content().contains("/supplier/store"));

        // Store Inventory
        SupportAiClient.AiReply storeInv = SupportProductGuide.reply("en", "what is stor invntry how we use");
        assertNotNull(storeInv);
        assertTrue(storeInv.content().contains("Store Inventory"));
        assertTrue(storeInv.content().contains("/supplier/inventory"));

        // Store User / Team
        SupportAiClient.AiReply storeUser = SupportProductGuide.reply("en", "how to add stor usre and staf");
        assertNotNull(storeUser);
        assertTrue(storeUser.content().contains("Store Users"));
        assertTrue(storeUser.content().contains("/supplier/team"));
        assertTrue(storeUser.content().contains("3 staff seats"));

        // Store Secret Key (must NOT escalate as secret leak!)
        SupportAiClient.AiReply secretKey = SupportProductGuide.reply("en", "what is stre secrete key how it benificary");
        assertNotNull(secretKey);
        assertFalse(secretKey.suggestTicket());
        assertTrue(secretKey.content().contains("Store Secret Key"));
        assertTrue(secretKey.content().contains("/settings/security"));

        // Label Crop
        SupportAiClient.AiReply labelCrop = SupportProductGuide.reply("en", "how to lable crpo for mesho");
        assertNotNull(labelCrop);
        assertTrue(labelCrop.content().contains("Label tools"));
        assertTrue(labelCrop.content().contains("/tools/labels"));

        // Trending Product
        SupportAiClient.AiReply trending = SupportProductGuide.reply("en", "what is trndng prodct benifit");
        assertNotNull(trending);
        assertTrue(trending.content().contains("Trending Products"));
        assertTrue(trending.content().contains("/trending"));

        // Photo Shoot
        SupportAiClient.AiReply shoot = SupportProductGuide.reply("en", "how we use ai foto shut");
        assertNotNull(shoot);
        assertTrue(shoot.content().contains("Product Photo Shoot"));
        assertTrue(shoot.content().contains("/shoot"));

        // Chrome Extension
        SupportAiClient.AiReply ext = SupportProductGuide.reply("en", "what is crome extention how it benificary");
        assertNotNull(ext);
        assertTrue(ext.content().contains("Chrome Extension"));
        assertTrue(ext.content().contains("/extension"));
    }

    @Test
    void answersMultiTopicPromptsWithCleanSummaries() {
        SupportAiClient.AiReply multi = SupportProductGuide.reply(
                "en", "tell me about lable crp and crome extention");
        assertNotNull(multi);
        assertFalse(multi.suggestTicket());
        assertTrue(multi.content().contains("Label Crop"));
        assertTrue(multi.content().contains("Chrome Extension"));

        SupportAiClient.AiReply invCompare = SupportProductGuide.reply(
                "en", "difference between store inventory and central inventory");
        assertNotNull(invCompare);
        assertTrue(invCompare.content().contains("Store Inventory"));
        assertTrue(invCompare.content().contains("Central Inventory"));
    }

    @Test
    void replyIfNativeRespectsNativeLocaleCoverage() {
        // English and Hindi have native Manual Bill guides.
        assertNotNull(SupportProductGuide.replyIfNative("en", "what is manula bill"));
        assertNotNull(SupportProductGuide.replyIfNative("hi", "manula bill kya hai"));
        // Bengali has no canned Manual Bill translation yet -> returns null so LLM + RAG replies in Bengali.
        assertNull(SupportProductGuide.replyIfNative("bn", "what is manula bill"));
        // Bengali DOES have native Trending guide.
        assertNotNull(SupportProductGuide.replyIfNative("bn", "treding prodct"));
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

        SupportAiClient.AiReply sharedBillKey = SupportProductGuide.reply("en", "my bill key is abc-123");
        assertNotNull(sharedBillKey);
        assertTrue(sharedBillKey.suggestTicket());
    }

    @Test
    void unknownQuestionStaysUnmatched() {
        assertNull(SupportProductGuide.reply("en", "why is my printer making a noise"));
    }
}
