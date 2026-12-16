package com.catalogstudio.supportticket.ai;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class MockSupportClient implements SupportAiClient {

    @Override
    public AiReply reply(String locale, List<ChatTurn> history, String userMessage, String kbContext) {
        String msg = userMessage == null ? "" : userMessage.toLowerCase(Locale.ROOT);
        String code = locale == null || locale.isBlank() ? "en" : locale.toLowerCase();

        if (containsAny(msg, "password", "otp", "api key", "secret", "refund", "cancel plan")) {
            return AiReply.escalate(SupportAiPrompts.escalateMessage(locale));
        }

        if (containsAny(msg, "trending", "ট্রেন্ড", "ट्रेंडिंग", "bestseller", "best seller", "viral product",
                "trending product", "trending products", "what is selling", "demand product")) {
            return new AiReply(SupportChatCopy.pick(code, SupportChatCopy.TRENDING), true, false);
        }

        if (containsAny(msg, "meesho calculator", "profit calculator", "commission calculator", "profit calc",
                "margin calculator", "rto return", "buyer price", "meesho profit", "selling price calculator")) {
            return new AiReply(SupportChatCopy.pick(code, SupportChatCopy.CALCULATOR), true, false);
        }

        if (containsAny(msg, "extension", "autofill", "chrome extension")) {
            return new AiReply(t(code,
                    "The Catalog Studio Chrome extension autofills Meesho listing fields from your workspace. Pair it from Extension while signed in. It does not crop shipping-label PDFs — use Seller tools → Label tools for that.",
                    "Catalog Studio Chrome ವಿಸ್ತರಣೆ workspace ಉತ್ಪನ್ನಗಳಿಂದ Meesho ಫೀಲ್ಡ್‌ಗಳನ್ನು ಭರ್ತಿ ಮಾಡುತ್ತದೆ. Extension ನಿಂದ pair ಮಾಡಿ. ಶಿಪ್ಪಿಂಗ್-ಲೇಬಲ್ crop ಗೆ Label tools ಬಳಸಿ.",
                    "Catalog Studio Chrome நீட்டிப்பு workspace பொருட்களிலிருந்து Meesho புலங்களை நிரப்பும். Extension-இல் pair செய்யவும். ஷிப்பிங்-லேபிள் crop-க்கு Label tools பயன்படுத்தவும்."), true, false);
        }

        if (containsAny(msg, "label", "crop", "merge pdf", "shipping label", "label crop", "label tools",
                "thermal", "prepare shipping", "flipkart label", "meesho label", "amazon label")) {
            return new AiReply(SupportChatCopy.pick(code, SupportChatCopy.LABEL_CROP), true, false);
        }

        if (containsAny(msg, "meesho")) {
            return new AiReply(t(code,
                    "Catalog Studio can sync Meesho via supplier-panel OMS when enabled. Use Marketplaces / Orders. Do not share Meesho passwords here.",
                    "ಸಕ್ರಿಯವಾದಾಗ Catalog Studio Meesho supplier-panel OMS ಮೂಲಕ ಸಿಂಕ್ ಮಾಡಬಹುದು. Marketplaces / Orders ಬಳಸಿ. ಪಾಸ್‌ವರ್ಡ್ ಹಂಚಬೇಡಿ.",
                    "இயக்கப்பட்டால் Catalog Studio Meesho supplier-panel OMS வழியாக ஒத்திசைக்கும். Marketplaces / Orders பயன்படுத்தவும். கடவுச்சொல் பகிர வேண்டாம்."), true, false);
        }

        if (containsAny(msg, "amazon", "flipkart")) {
            return new AiReply(t(code,
                    "Amazon (SP-API) and Flipkart connections are under Marketplaces / OMS. Never paste client secrets in chat.",
                    "Amazon (SP-API) ಮತ್ತು Flipkart ಸಂಪರ್ಕಗಳು Marketplaces / OMS ನಲ್ಲಿವೆ. Client secret ಚಾಟ್‌ನಲ್ಲಿ ಹಾಕಬೇಡಿ.",
                    "Amazon (SP-API) மற்றும் Flipkart இணைப்புகள் Marketplaces / OMS-இல் உள்ளன. Client secret அரட்டையில் ஒட்ட வேண்டாம்."), true, false);
        }

        if (containsAny(msg, "party khata", "khata", "udhaar", "उधार", "खाता")) {
            return new AiReply(t(code,
                    "Party Khata is your wholesale credit (udhaar) book.\n"
                            + "1. Open Live Stock → Khata & Stock Ledger.\n"
                            + "2. Use the Khata tab to see each party’s balance, credit bills, and payments.\n"
                            + "3. Record partial or full payments to update udhaar.\n"
                            + "4. Use the Stock Ledger tab for stock movement history (not money credit).\n"
                            + "If you need help with a specific party balance, create a Support Ticket.",
                    "Party Khata ನಿಮ್ಮ wholesale credit (udhaar) ಪುಸ್ತಕ.\n"
                            + "1. Live Stock → Khata & Stock Ledger ತೆರೆಯಿರಿ.\n"
                            + "2. Khata tab ನಲ್ಲಿ ಪ್ರತಿ party balance/payments ನೋಡಿ.\n"
                            + "3. Partial/full payment ದಾಖಲಿಸಿ.\n"
                            + "4. Stock Ledger tab ಸ್ಟಾಕ್ ಚಲನೆಗೆ (ಹಣವಲ್ಲ).\n"
                            + "ನಿರ್ದಿಷ್ಟ party ಸಹಾಯಕ್ಕೆ Support Ticket ರಚಿಸಿ.",
                    "Party Khata உங்கள் wholesale கடன் (udhaar) புத்தகம்.\n"
                            + "1. Live Stock → Khata & Stock Ledger திறக்கவும்.\n"
                            + "2. Khata தாவலில் ஒவ்வொரு party இருப்பு/பணம் பார்க்கவும்.\n"
                            + "3. பகுதி/முழு பணம் பதிவு செய்யவும்.\n"
                            + "4. Stock Ledger தாவல் இருப்பு நகர்வுக்கானது (பணம் அல்ல).\n"
                            + "குறிப்பிட்ட party உதவிக்கு Support Ticket உருவாக்கவும்."),
                    true, false);
        }

        if (containsAny(msg, "wholesale", "supplier", "gstin", "live stock", "livestock", "live-stock",
                "লাইভ স্টক", "लाइव स्टॉक", "create supplier", "supplier account", "supplier store")
                || (msg.contains("live") && msg.contains("stock"))) {
            return new AiReply(SupportChatCopy.pick(code, SupportChatCopy.LIVE_STOCK), true, false);
        }

        if (containsAny(msg, "refer", "referral", "refer and earn", "refer & earn", "reward coupon", "रेफर")) {
            return new AiReply(t(code,
                    "How to use Refer & Earn:\n"
                            + "1. Open Account → Refer & Earn in the dashboard.\n"
                            + "2. Copy your unique referral code or referral link and share it with other sellers.\n"
                            + "3. When a friend signs up using your code/link and activates a paid plan, you earn a reward coupon.\n"
                            + "4. Apply your reward coupon from the dropdown on the Subscription checkout page to get a discount on your next plan.",
                    "Refer & Earn ಬಳಸುವುದು ಹೇಗೆ:\n"
                            + "1. Dashboard → Account → Refer & Earn ತೆರೆಯಿರಿ.\n"
                            + "2. ನಿಮ್ಮ referral code ಅಥವಾ link ಅನ್ನು ಇತರ ಮಾರಾಟಗಾರರೊಂದಿಗೆ ಹಂಚಿಕೊಳ್ಳಿ.\n"
                            + "3. ಅವರು ನಿಮ್ಮ ಕೋಡ್ ಬಳಸಿ ಪಾವತಿಸಿದ ಪ್ಲಾನ್ ಖರೀದಿಸಿದಾಗ ನಿಮಗೆ reward coupon ಸಿಗುತ್ತದೆ.\n"
                            + "4. Subscription checkout ಪುಟದಲ್ಲಿ ಆ coupon ಬಳಸಿ ರಿಯಾಯಿತಿ ಪಡೆಯಿರಿ.",
                    "Refer & Earn பயன்படுத்துவது எப்படி:\n"
                            + "1. Dashboard → Account → Refer & Earn திறக்கவும்.\n"
                            + "2. உங்கள் referral code அல்லது link-ஐ பிற விற்பனையாளர்களுடன் பகிரவும்.\n"
                            + "3. அவர்கள் உங்கள் குறியீட்டைப் பயன்படுத்தி கட்டணத் திட்டத்தை வாங்கும்போது reward coupon கிடைக்கும்.\n"
                            + "4. Subscription checkout பக்கத்தில் அந்த coupon-ஐப் பயன்படுத்தி தள்ளுபடி பெறுங்கள்."),
                    true, false);
        }

        if (containsAny(msg, "billing", "subscription", "plan", "quota", "payment", "cashfree")) {
            return new AiReply(SupportChatCopy.pick(code, SupportChatCopy.BILLING), true, false);
        }

        if (containsAny(msg, "shoot", "photo ai", "ai photo", "ai image", "catalog photo", "product photo", "image generation")) {
            return new AiReply(t(code,
                    "Product Shoot prepares AI catalog photos and uses plan photo quota. Open Shoot in the dashboard. Separate from Trending.",
                    "Product Shoot AI ಕ್ಯಾಟಲಾಗ್ ಫೋಟೋಗಳನ್ನು ತಯಾರಿಸುತ್ತದೆ ಮತ್ತು ಫೋಟೋ ಕೋಟಾ ಬಳಸುತ್ತದೆ. Dashboard → Shoot ತೆರೆಯಿರಿ. Trending ನಿಂದ ಬೇರೆ.",
                    "Product Shoot AI அட்டவணை புகைப்படங்களை உருவாக்கி கோட்டா பயன்படுத்தும். Dashboard → Shoot திறக்கவும். Trending அல்ல."), true, false);
        }

        if (containsAny(msg, "inventory", "stock", "variant")) {
            return new AiReply(t(code,
                    "Inventory tracks on-hand quantities for products and variants. Wholesale goods receipts can credit stock.",
                    "Inventory ಉತ್ಪನ್ನ/ವೇರಿಯಂಟ್ ಸ್ಟಾಕ್ ಅನ್ನು ಟ್ರ್ಯಾಕ್ ಮಾಡುತ್ತದೆ. Wholesale goods receipt ಸ್ಟಾಕ್ ಹೆಚ್ಚಿಸಬಹುದು.",
                    "Inventory தயாரிப்பு/வேரியன்ட் இருப்பு கண்காணிக்கும். Wholesale goods receipt இருப்பை அதிகரிக்கலாம்."), true, false);
        }

        if (containsAny(msg, "order", "oms", "courier", "shiprocket", "delhivery")) {
            return new AiReply(t(code,
                    "The OMS board collects marketplace orders for fulfilment and courier labels when configured. Include the order number in a ticket if needed.",
                    "OMS ಬೋರ್ಡ್ ಮಾರುಕಟ್ಟೆ ಆರ್ಡರ್‌ಗಳು ಮತ್ತು ಕೊರಿಯರ್ ಲೇಬಲ್‌ಗಳನ್ನು ನಿರ್ವಹಿಸುತ್ತದೆ. ಟಿಕೆಟ್‌ನಲ್ಲಿ ಆರ್ಡರ್ ಸಂಖ್ಯೆ ಸೇರಿಸಿ.",
                    "OMS பலகை சந்தை ஆர்டர்கள் மற்றும் கூரியர் லேபிள்களை நிர்வகிக்கும். டிக்கெட்டில் ஆர்டர் எண் சேர்க்கவும்."), true, false);
        }

        // Never dump arbitrary KB snippets for unmatched intents (caused Google Sign-In answers).
        return AiReply.escalate(SupportAiPrompts.escalateMessage(locale));
    }

    /** Shorter intents: kn/ta localized; other locales use English until mapped in SupportChatCopy. */
    private static String t(String code, String en, String kn, String ta) {
        return SupportChatCopy.pick(code, Map.ofEntries(
                Map.entry("en", en),
                Map.entry("kn", kn),
                Map.entry("ta", ta),
                Map.entry("hi", en),
                Map.entry("bn", en),
                Map.entry("mr", en),
                Map.entry("gu", en),
                Map.entry("pa", en),
                Map.entry("ur", en),
                Map.entry("or", en),
                Map.entry("ja", en),
                Map.entry("zh", en)
        ));
    }

    private boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}
