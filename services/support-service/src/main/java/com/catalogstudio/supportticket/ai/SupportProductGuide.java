package com.catalogstudio.supportticket.ai;

import java.util.Locale;

/**
 * In-memory answers for core Catalog Studio product questions.
 * These replies do not call the database, embeddings, marketplace feeds, or an LLM.
 */
public final class SupportProductGuide {

    private SupportProductGuide() {}

    public static SupportAiClient.AiReply reply(String locale, String userMessage) {
        String msg = userMessage == null ? "" : userMessage.toLowerCase(Locale.ROOT);
        if (msg.isBlank()) {
            return null;
        }
        String code = locale == null || locale.isBlank() ? "en" : locale.toLowerCase(Locale.ROOT);

        if (sharesSecret(msg) || containsAny(msg, "refund", "cancel plan")) {
            return SupportAiClient.AiReply.escalate(SupportAiPrompts.escalateMessage(locale));
        }
        if (mentions(msg, "trending", "treding", "tranding", "trendng", "bestseller", "best seller",
                "viral product", "what is selling", "demand product")
                || msg.contains("ট্রেন্ড") || msg.contains("ट्रेंड")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.TRENDING));
        }
        if (mentions(msg, "calculator", "calculater", "profit calc", "margin calculator")
                || containsAny(msg, "meesho calculator", "profit calculator", "commission calculator",
                "meesho profit", "selling price calculator", "rto return")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.CALCULATOR));
        }
        if (containsAny(msg, "sales analytics", "analytics", "aov", "average order", "kpi", "low stock")
                || mentions(msg, "analytics")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.ANALYTICS));
        }
        if (mentions(msg, "analysis", "analyse", "analyze", "anaysis", "analysys")
                || containsAny(msg, "product analysis", "listing generator", "seo title", "photo analysis")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.PRODUCT_ANALYSIS));
        }
        if (containsAny(msg, "label crop", "shipping label", "label tools", "merge pdf", "thermal",
                "prepare shipping", "flipkart label", "meesho label", "amazon label")
                || (mentions(msg, "crop") && containsAny(msg, "label", "lable", "pdf", "meesho", "flipkart", "amazon"))) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.LABEL_CROP));
        }
        if (containsAny(msg, "shoot", "photo ai", "ai photo", "ai image", "catalog photo", "product photo",
                "image generation")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.SHOOT));
        }
        if (containsAny(msg, "hashicorp", "hashi corp", "bill key", "bill lock", "data security", "owner key",
                "store vault", "recovery code", "rotate key", "rotate the key", "rotate the bill",
                "optional bill lock", "seal bills", "password stored", "password hash", "bcrypt",
                "बिल लॉक", "बिल कुंजी", "कुंजी बदलें")
                || mentions(msg, "encrypt", "encryption", "security")
                || (containsAny(msg, "password") && containsAny(msg, "stored", "hash", "hashed", "encrypted", "safe"))) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.SECURITY));
        }
        if (containsAny(msg, "store team", "store manager", "billing clerk", "inventory clerk",
                "staff seat", "staff login", "team role")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.STORE_TEAM));
        }
        if (containsAny(msg, "forgot password", "reset password", "google sign", "sign in", "login")
                || containsAny(msg, "password", "otp")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.ACCOUNT));
        }
        if (containsAny(msg, "extension", "autofill", "chrome extension")) {
            return grounded(SupportChatCopy.pick(code, MapOf.EXTENSION));
        }
        if (containsAny(msg, "party khata", "khata", "udhaar", "उधार", "खाता")) {
            return grounded(SupportChatCopy.pick(code, MapOf.KHATA));
        }
        if (containsAny(msg, "wholesale", "supplier", "gstin", "live stock", "livestock", "live-stock",
                "create supplier", "supplier account", "supplier store")
                || (msg.contains("live") && msg.contains("stock"))) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.LIVE_STOCK));
        }
        if (containsAny(msg, "gstr", "gstr-1", "gst bill", "store bill", "tax invoice", "bill history",
                "my bills", "wholesale bill")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.GST_BILLS));
        }
        if (containsAny(msg, "marketplace", "connect meesho", "connect amazon", "connect flipkart",
                "myntra", "sp-api", "oms sync")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.MARKETPLACE));
        }
        if (containsAny(msg, "promo campaign", "whatsapp campaign", "sms campaign", "email campaign",
                "campaigns")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.CAMPAIGNS));
        }
        if (containsAny(msg, "refer", "referral", "refer and earn", "refer & earn", "reward coupon")) {
            return grounded(SupportChatCopy.pick(code, MapOf.REFER));
        }
        if (containsAny(msg, "billing", "subscription", "quota", "payment", "cashfree", "recharge",
                "my plan", "plan expired")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.BILLING));
        }
        if (containsAny(msg, "inventory", "variant") || (msg.contains("stock") && !msg.contains("live"))) {
            return grounded(SupportChatCopy.pick(code, MapOf.INVENTORY));
        }
        if (containsAny(msg, "oms", "courier", "shiprocket", "delhivery")
                || (msg.contains("order") && !msg.contains("border"))) {
            return grounded(SupportChatCopy.pick(code, MapOf.OMS));
        }
        if (containsAny(msg, "what can you", "what do you", "help me", "catalog studio features",
                "which tools", "seller tools")
                || msg.equals("help") || msg.equals("hi") || msg.equals("hello")) {
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.OVERVIEW));
        }
        return null;
    }

    static boolean sharesSecret(String message) {
        return containsAny(message,
                "my password is", "password is", "password:", "otp is", "otp:",
                "api key is", "api key:", "secret is", "secret:", "here is my password",
                "here's my password")
                || (message.contains("otp") && message.matches(".*\\b\\d{4,8}\\b.*"));
    }

    private static SupportAiClient.AiReply grounded(String content) {
        return new SupportAiClient.AiReply(content, true, false);
    }

    static boolean mentions(String message, String... needles) {
        String[] tokens = message.split("[^\\p{L}\\p{N}]+");
        for (String needle : needles) {
            String n = needle.toLowerCase(Locale.ROOT);
            if (n.contains(" ")) {
                if (message.contains(n)) {
                    return true;
                }
                continue;
            }
            for (String token : tokens) {
                if (closeEnough(token, n)) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean closeEnough(String token, String canonical) {
        if (token == null || canonical == null) {
            return false;
        }
        if (token.equals(canonical)) {
            return true;
        }
        int max = canonical.length() >= 8 ? 2 : canonical.length() >= 5 ? 1 : 0;
        if (max == 0 || Math.abs(token.length() - canonical.length()) > max) {
            return false;
        }
        return levenshtein(token, canonical) <= max;
    }

    private static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] curr = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] swap = prev;
            prev = curr;
            curr = swap;
        }
        return prev[b.length()];
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /** Short canned replies kept next to the guide so MockSupportClient stays thin. */
    static final class MapOf {
        static final java.util.Map<String, String> EXTENSION = java.util.Map.of(
                "en",
                "The Catalog Studio Chrome extension autofills Meesho listing fields from your workspace. Pair it from Seller tools → Extension while signed in. It does not crop shipping-label PDFs — use Seller tools → Label tools for that.");
        static final java.util.Map<String, String> KHATA = java.util.Map.of(
                "en",
                """
                        Party Khata is your wholesale credit (udhaar) book.
                        1) Open Live Stock → Khata & Stock Ledger.
                        2) Use the Khata tab to see each party’s balance, credit bills, and payments.
                        3) Record partial or full payments to update udhaar.
                        4) Use the Stock Ledger tab for stock movement history.
                        """.trim());
        static final java.util.Map<String, String> REFER = java.util.Map.of(
                "en",
                """
                        How to use Refer & Earn:
                        1) Open Account → Refer & Earn.
                        2) Copy your referral code or link and share it with other sellers.
                        3) When a friend signs up with your code and activates a paid plan, you earn a reward coupon.
                        4) Apply that coupon on Subscription checkout.
                        """.trim());
        static final java.util.Map<String, String> INVENTORY = java.util.Map.of(
                "en",
                "Inventory tracks on-hand quantities for products and variants. Open OMS & Inventory → Inventory. Wholesale goods receipts can credit stock after a buyer confirms delivery.");
        static final java.util.Map<String, String> OMS = java.util.Map.of(
                "en",
                "The OMS board collects marketplace orders for fulfilment. Open Orders / OMS, update dispatch, and print courier labels when Shiprocket or Delhivery is configured.");
    }
}
