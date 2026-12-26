package com.catalogstudio.supportticket.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Typo-tolerant, weighted multi-signal intent router for Catalog Studio product questions.
 * Handles heavy spelling mistakes, Hinglish, glued compound words, and multi-topic prompts
 * without calling external APIs, databases, or an LLM.
 */
public final class SupportProductGuide {

    private SupportProductGuide() {}

    private record TopicMatch(String id, int score, Map<String, String> copy) {}

    /**
     * Returns an instant grounded reply for any recognized Catalog Studio feature question,
     * falling back to English copy when a specific locale does not yet have a canned translation.
     */
    public static SupportAiClient.AiReply reply(String locale, String userMessage) {
        return resolve(locale, userMessage, false);
    }

    /**
     * Returns an instant reply ONLY if the guide has native copy for the requested locale
     * (or for mandatory security/refund escalations). Allows an external LLM + RAG pipeline
     * to answer natively in languages like Bengali/Tamil/Marathi when configured.
     */
    public static SupportAiClient.AiReply replyIfNative(String locale, String userMessage) {
        return resolve(locale, userMessage, true);
    }

    private static SupportAiClient.AiReply resolve(String locale, String userMessage, boolean requireNativeLocale) {
        if (userMessage == null || userMessage.isBlank()) {
            return null;
        }
        String rawLower = userMessage.trim().toLowerCase(Locale.ROOT);
        SupportTextNormalizer.NormalizedQuery q = SupportTextNormalizer.normalize(userMessage);
        String code = locale == null || locale.isBlank() ? "en" : locale.trim().toLowerCase(Locale.ROOT);

        // Mandatory safety & billing-action escalations always run first.
        if (sharesSecret(rawLower) || isEscalationRequest(q, rawLower)) {
            return SupportAiClient.AiReply.escalate(SupportAiPrompts.escalateMessage(locale));
        }

        List<TopicMatch> matches = scoreAllTopics(q, rawLower);
        if (matches.isEmpty()) {
            return null;
        }
        matches.sort(Comparator.comparingInt(TopicMatch::score).reversed());

        TopicMatch top = matches.getFirst();

        // Multi-topic support: if the user explicitly asked about 2-3 distinct features in one message
        // (for example, "difference between store inventory and central inventory" or
        // "tell me about label crop and chrome extension"), answer all of them cleanly.
        List<TopicMatch> strongDistinct = matches.stream()
                .filter(m -> !"OVERVIEW".equals(m.id()))
                .filter(m -> m.score() >= 14)
                .toList();

        if (strongDistinct.size() >= 4) {
            if (requireNativeLocale && !SupportChatCopy.hasNativeLocale(code, SupportChatCopy.OVERVIEW)) {
                return null;
            }
            return grounded(SupportChatCopy.pick(code, SupportChatCopy.OVERVIEW));
        }

        if (strongDistinct.size() >= 2 && ("en".equals(code) || !requireNativeLocale)) {
            StringBuilder combined = new StringBuilder();
            combined.append("Here is a clear summary of the features you asked about:\n\n");
            for (TopicMatch m : strongDistinct) {
                String summary = SupportChatCopy.SHORT_SUMMARY_EN.get(m.id());
                if (summary != null) {
                    combined.append(summary).append("\n\n");
                }
            }
            combined.append("Ask about any one of these features (for example, \"How to use ")
                    .append(readableName(strongDistinct.getFirst().id()))
                    .append("?\") for complete step-by-step instructions.");
            return grounded(combined.toString().trim());
        }

        if (requireNativeLocale && !SupportChatCopy.hasNativeLocale(code, top.copy())) {
            return null;
        }
        return grounded(SupportChatCopy.pick(code, top.copy()));
    }

    private static List<TopicMatch> scoreAllTopics(SupportTextNormalizer.NormalizedQuery q, String rawLower) {
        List<TopicMatch> out = new ArrayList<>();

        // 1) Store Secret Key / Optional Bill Lock / Data Security
        int security = 0;
        if (q.hasAny("hashicorp", "bcrypt", "vault", "seal", "sealed", "encrypt", "encryption",
                "security", "recovery", "rotate")) {
            security += 12;
        }
        if (q.has("secret") && q.has("key")) {
            security += 15;
        } else if (q.has("secret") && q.hasAny("store", "bill", "lock", "unlock")) {
            security += 13;
        }
        if (q.has("store") && q.has("key") && !q.has("pairing")) {
            security += 13;
        }
        if (q.has("bill") && q.hasAny("key", "lock", "unlock")) {
            security += 15;
        }
        if (q.has("password") && q.rawContainsAny("stored", "hash", "hashed", "encrypted", "safe", "secure")) {
            security += 14;
        }
        if (q.has("support") && q.has("grant")) {
            security += 12;
        }
        if (q.hasAny("pan", "bank") && q.hasAny("encrypt", "encryption", "security", "safe", "masked")) {
            security += 10;
        }
        addIfMatched(out, "SECURITY", security, SupportChatCopy.SECURITY);

        // 2) Manual Bill / Offline Walk-in Billing
        int manualBill = 0;
        if (q.has("manual") && q.hasAny("bill", "bills", "billing", "invoice")) {
            manualBill += 16;
        } else if (q.has("offline") && q.hasAny("bill", "bills", "billing", "invoice")) {
            manualBill += 15;
        } else if (q.has("manual") && !q.has("courier")) {
            manualBill += 11;
        }
        if (q.rawContainsAny("walk in bill", "walk-in bill", "kacha bill", "kachha bill", "offline billing")) {
            manualBill += 15;
        }
        addIfMatched(out, "MANUAL_BILL", manualBill, SupportChatCopy.MANUAL_BILL);

        // 3) Create Supplier Store / Wholesale Store Setup
        int storeCreate = 0;
        if (q.has("store") && q.has("create")
                && !q.hasAny("manual", "offline", "bill", "bills", "invoice", "campaign", "coupon", "coupons", "ticket")) {
            storeCreate += 15;
        } else if (q.has("supplier") && q.has("create")
                && !q.hasAny("manual", "offline", "bill", "bills", "invoice", "campaign", "coupon", "coupons", "ticket")) {
            storeCreate += 14;
        }
        if (q.has("gstin")) {
            storeCreate += 11;
        }
        if (q.has("supplier") && q.has("store")
                && !q.hasAny("inventory", "team", "staff", "user", "users", "seat", "seats",
                        "coupon", "coupons", "bill", "bills", "key", "lock", "secret", "khata")) {
            storeCreate += 11;
        }
        addIfMatched(out, "STORE_CREATE", storeCreate, SupportChatCopy.STORE_CREATE);

        // 4) Store Inventory / Supplier Inventory
        int storeInventory = 0;
        if (q.hasAny("store", "supplier") && q.has("inventory")) {
            storeInventory += 16;
        } else if (q.hasAny("store", "supplier") && q.hasAny("stock", "variant", "variants") && !q.has("live")) {
            storeInventory += 13;
        }
        if (q.rawContainsAny("reuse analyzed", "hide already added", "edit product", "supplier inventory")
                && !q.has("central")) {
            storeInventory += 14;
        }
        addIfMatched(out, "STORE_INVENTORY", storeInventory, SupportChatCopy.STORE_INVENTORY);

        // 5) Central Inventory (Master Warehouse Stock)
        int centralInventory = 0;
        if (q.has("central") && q.hasAny("inventory", "stock")) {
            centralInventory += 16;
        } else if (q.has("inventory") && !q.hasAny("store", "supplier", "clerk")) {
            centralInventory += 12;
        } else if (q.hasAny("variant", "variants", "sku", "warehouse", "restock")
                && !q.hasAny("store", "supplier")) {
            centralInventory += 10;
        } else if (q.has("stock") && !q.hasAny("live", "store", "supplier", "ledger")
                && !q.rawContainsAny("low stock")) {
            centralInventory += 10;
        }
        addIfMatched(out, "CENTRAL_INVENTORY", centralInventory, SupportChatCopy.CENTRAL_INVENTORY);

        // 6) Store Users / Supplier Store Team & Staff Roles
        int storeTeam = 0;
        if (q.hasAny("store", "supplier")
                && q.hasAny("user", "users", "staff", "team", "manager", "clerk", "seat", "seats", "role", "roles", "invite")) {
            storeTeam += 16;
        }
        if (q.has("staff") && q.has("login")) {
            storeTeam += 16;
        } else if (q.hasAny("staff", "clerk", "seat", "seats")) {
            storeTeam += 13;
        }
        if (q.has("team") && q.hasAny("role", "roles", "invite", "manager", "store", "supplier")) {
            storeTeam += 13;
        }
        if (q.has("manager") && !q.hasAny("order", "orders")) {
            storeTeam += 10;
        }
        addIfMatched(out, "STORE_TEAM", storeTeam, SupportChatCopy.STORE_TEAM);

        // 7) OMS (Order Management System / Order Manager)
        int oms = 0;
        if (q.has("oms")) {
            oms += 15;
        }
        if (q.hasAny("order", "orders")
                && q.hasAny("manager", "sync", "courier", "dispatch", "fulfilment", "shiprocket", "delhivery")) {
            oms += 15;
        }
        if (q.hasAny("shiprocket", "delhivery", "courier")) {
            oms += 13;
        }
        if (q.hasAny("order", "orders")
                && !q.hasAny("live", "wholesale", "supplier", "aov", "analytics", "billing", "manual")) {
            oms += 10;
        }
        addIfMatched(out, "OMS", oms, SupportChatCopy.OMS);

        // 8) Shipping Label Crop & Merge PDF
        int labelCrop = 0;
        if (q.hasAny("label", "labels")
                && q.hasAny("crop", "shipping", "thermal", "pdf", "meesho", "flipkart", "amazon")) {
            labelCrop += 16;
        }
        if (q.has("merge") && q.has("pdf")) {
            labelCrop += 15;
        }
        if (q.has("crop") && q.hasAny("pdf", "meesho", "flipkart", "amazon", "shipping", "thermal")) {
            labelCrop += 14;
        } else if (q.has("crop") && !q.hasAny("photo", "image", "shoot")) {
            labelCrop += 12;
        }
        if (q.has("thermal") || q.rawContainsAny("label tools", "prepare shipping")) {
            labelCrop += 13;
        }
        addIfMatched(out, "LABEL_CROP", labelCrop, SupportChatCopy.LABEL_CROP);

        // 9) Trending Products Research
        int trending = 0;
        if (q.hasAny("trending", "bestseller", "viral")) {
            trending += 16;
        }
        if (q.has("demand") && q.hasAny("product", "products")) {
            trending += 12;
        }
        if (q.has("research") && q.hasAny("product", "products", "marketplace", "meesho", "flipkart", "amazon")) {
            trending += 11;
        }
        addIfMatched(out, "TRENDING", trending, SupportChatCopy.TRENDING);

        // 10) Product Photo Shoot (AI Catalog Photography)
        int shoot = 0;
        if (q.has("shoot")) {
            shoot += 16;
        }
        if (q.rawContainsAny("photo ai", "ai photo", "ai image", "catalog photo", "product photo", "image generation")
                && !q.hasAny("analysis", "analyze", "inventory", "store", "supplier")) {
            shoot += 13;
        }
        if (q.has("photo") && q.hasAny("model", "camera", "catalog") && !q.hasAny("analysis", "analyze", "store", "supplier")) {
            shoot += 11;
        }
        addIfMatched(out, "SHOOT", shoot, SupportChatCopy.SHOOT);

        // 11) Chrome Extension (Meesho Listing Autofill)
        int extension = 0;
        if (q.hasAny("chrome", "extension", "autofill")) {
            extension += 16;
        }
        if (q.has("pairing") && q.has("key")) {
            extension += 15;
        }
        if (q.has("browser") && q.hasAny("meesho", "listing")) {
            extension += 11;
        }
        addIfMatched(out, "EXTENSION", extension, SupportChatCopy.EXTENSION);

        // 12) AI Product Analysis & Listing Generator
        int analysis = 0;
        if (q.hasAny("analysis", "analyze")) {
            analysis += 16;
        }
        if (q.rawContainsAny("listing generator", "seo title", "photo analysis")) {
            analysis += 14;
        }
        if (q.has("listing") && q.hasAny("seo", "title", "description")) {
            analysis += 12;
        }
        addIfMatched(out, "PRODUCT_ANALYSIS", analysis, SupportChatCopy.PRODUCT_ANALYSIS);

        // 13) Meesho Profit Calculator
        int calculator = 0;
        if (q.has("calculator")) {
            calculator += 16;
        }
        if (q.has("rto")) {
            calculator += 13;
        }
        if (q.hasAny("profit", "margin", "commission")
                && q.hasAny("meesho", "packing", "ads", "return", "shipping", "gst")) {
            calculator += 14;
        } else if (q.hasAny("profit", "margin")) {
            calculator += 11;
        }
        addIfMatched(out, "CALCULATOR", calculator, SupportChatCopy.CALCULATOR);

        // 14) Live Stock Wholesale Marketplace
        int liveStock = 0;
        if (q.has("live") && q.has("stock")) {
            liveStock += 14;
        }
        if (q.has("goods") && q.has("receipt")) {
            liveStock += 14;
        }
        if (q.has("wholesale")
                && !q.hasAny("bill", "bills", "manual", "khata", "udhaar", "coupon", "coupons",
                        "create", "inventory", "team", "staff", "user", "users")) {
            liveStock += 12;
        }
        if (q.hasAny("buyer", "retailer") && q.hasAny("wholesale", "supplier", "live")) {
            liveStock += 11;
        }
        addIfMatched(out, "LIVE_STOCK", liveStock, SupportChatCopy.LIVE_STOCK);

        // 15) Party Khata & Stock Book
        int khata = 0;
        if (q.hasAny("khata", "udhaar")) {
            khata += 16;
        }
        if (q.has("party") && q.hasAny("ledger", "credit", "balance", "payment", "payments")) {
            khata += 14;
        }
        if (q.has("stock") && q.has("ledger")) {
            khata += 13;
        }
        addIfMatched(out, "KHATA", khata, SupportChatCopy.KHATA);

        // 16) GST Bills, Store Bills, My Bills & GSTR-1 Export
        int gstBills = 0;
        if (q.has("gstr")) {
            gstBills += 16;
        }
        if (q.has("gst") && q.hasAny("bill", "bills", "invoice", "excel") && !q.hasAny("manual", "offline")) {
            gstBills += 14;
        }
        if (q.rawContainsAny("store bill", "my bills", "bill history", "wholesale bill", "tax invoice")
                && !q.hasAny("manual", "offline", "key", "lock")) {
            gstBills += 14;
        }
        if (q.hasAny("bill", "bills", "invoice") && q.has("excel") && !q.hasAny("key", "lock")) {
            gstBills += 12;
        }
        addIfMatched(out, "GST_BILLS", gstBills, SupportChatCopy.GST_BILLS);

        // 17) Marketplace Connections
        int marketplace = 0;
        if (q.has("connect") && q.hasAny("meesho", "flipkart", "amazon", "myntra", "marketplace", "marketplaces")) {
            marketplace += 15;
        }
        if (q.hasAny("marketplace", "marketplaces")
                && !q.hasAny("trending", "label", "crop", "analytics", "oms", "calculator")) {
            marketplace += 12;
        }
        if (q.has("myntra") && !q.hasAny("analytics", "oms")) {
            marketplace += 11;
        }
        addIfMatched(out, "MARKETPLACE", marketplace, SupportChatCopy.MARKETPLACE);

        // 18) Sales Analytics & Dashboard KPIs
        int analytics = 0;
        if (q.hasAny("analytics", "aov", "kpi")) {
            analytics += 16;
        }
        if (q.hasAny("revenue", "graph", "chart")) {
            analytics += 12;
        }
        if (q.rawContainsAny("low stock") && !q.has("live")) {
            analytics += 12;
        }
        addIfMatched(out, "ANALYTICS", analytics, SupportChatCopy.ANALYTICS);

        // 19) Promo Campaigns
        int campaigns = 0;
        if (q.hasAny("campaign", "campaigns", "promo", "whatsapp", "sms", "marketing")) {
            campaigns += 15;
        }
        addIfMatched(out, "CAMPAIGNS", campaigns, SupportChatCopy.CAMPAIGNS);

        // 20) Supplier Store Coupons
        int storeCoupons = 0;
        if (q.hasAny("store", "supplier") && q.hasAny("coupon", "coupons", "discount")) {
            storeCoupons += 15;
        }
        addIfMatched(out, "STORE_COUPONS", storeCoupons, SupportChatCopy.STORE_COUPONS);

        // 21) Refer & Earn
        int refer = 0;
        if (q.hasAny("refer", "referral", "reward")) {
            refer += 15;
        }
        addIfMatched(out, "REFER", refer, SupportChatCopy.REFER);

        // 22) Subscription Plans, Cashfree Checkout & Quotas
        int billing = 0;
        if (q.hasAny("subscription", "quota", "recharge", "cashfree", "plans")) {
            billing += 14;
        }
        if (q.has("plan") && !q.hasAny("staff", "team", "store")) {
            billing += 11;
        }
        if (q.has("billing") && !q.hasAny("manual", "offline", "clerk", "store", "gst", "gstr", "bill")) {
            billing += 11;
        }
        if (q.has("payment") && !q.hasAny("khata", "udhaar", "party", "seat", "seats", "campaign")) {
            billing += 10;
        }
        if (q.has("coupon") && !q.hasAny("store", "supplier")) {
            billing += 10;
        }
        addIfMatched(out, "BILLING", billing, SupportChatCopy.BILLING);

        // 23) Account, Login, Google Sign-In & Languages
        int account = 0;
        if (q.hasAny("google", "forgot", "otp", "language", "locale")) {
            account += 13;
        }
        if (q.hasAny("login", "signin") && !q.hasAny("staff", "clerk", "team")) {
            account += 13;
        }
        if (q.has("reset") && q.has("password")) {
            account += 15;
        } else if (q.has("password")
                && !q.rawContainsAny("stored", "hash", "hashed", "encrypted", "safe", "secure")) {
            account += 11;
        }
        addIfMatched(out, "ACCOUNT", account, SupportChatCopy.ACCOUNT);

        // 24) App Guide & Tutorials
        int tutorials = 0;
        if (q.hasAny("tutorial", "tutorials", "video", "videos")) {
            tutorials += 13;
        } else if (q.has("guide") && out.isEmpty()) {
            tutorials += 10;
        }
        addIfMatched(out, "TUTORIALS", tutorials, SupportChatCopy.TUTORIALS);

        // 25) Complete Feature Overview / Help
        if (out.isEmpty() && (q.rawContainsAny("what can you", "what do you", "help me", "catalog studio features",
                "which tools", "seller tools", "all feature", "all feeds", "list of features")
                || rawLower.equals("help") || rawLower.equals("hi") || rawLower.equals("hello")
                || rawLower.equals("hey") || rawLower.equals("menu"))) {
            out.add(new TopicMatch("OVERVIEW", 10, SupportChatCopy.OVERVIEW));
        }

        return out;
    }

    private static void addIfMatched(
            List<TopicMatch> out, String id, int score, Map<String, String> copy) {
        if (score >= 10) {
            out.add(new TopicMatch(id, score, copy));
        }
    }

    private static String readableName(String topicId) {
        return switch (topicId) {
            case "OMS" -> "OMS";
            case "MANUAL_BILL" -> "Manual Bill";
            case "STORE_CREATE" -> "Create Supplier Store";
            case "STORE_INVENTORY" -> "Store Inventory";
            case "CENTRAL_INVENTORY" -> "Central Inventory";
            case "STORE_TEAM" -> "Store Team";
            case "SECURITY" -> "Store Secret Key";
            case "LABEL_CROP" -> "Label Crop";
            case "TRENDING" -> "Trending Products";
            case "SHOOT" -> "Product Photo Shoot";
            case "EXTENSION" -> "Chrome Extension";
            case "PRODUCT_ANALYSIS" -> "Product Analysis";
            case "CALCULATOR" -> "Meesho Profit Calculator";
            case "LIVE_STOCK" -> "Live Stock";
            case "KHATA" -> "Party Khata";
            case "GST_BILLS" -> "GST Bills & GSTR-1";
            case "MARKETPLACE" -> "Marketplaces";
            case "ANALYTICS" -> "Sales Analytics";
            case "CAMPAIGNS" -> "Promo Campaigns";
            case "STORE_COUPONS" -> "Supplier Coupons";
            case "REFER" -> "Refer & Earn";
            case "BILLING" -> "Subscription";
            case "ACCOUNT" -> "Account & Login";
            case "TUTORIALS" -> "App Guide";
            default -> "Catalog Studio";
        };
    }

    static boolean isEscalationRequest(SupportTextNormalizer.NormalizedQuery q, String rawLower) {
        // Refund or plan cancellation requires human billing support.
        // Do not escalate general questions about "buyer refund account encryption" or "return policy".
        if (q.has("refund") && !q.hasAny("encrypt", "encryption", "security", "campaign", "campaigns")) {
            return true;
        }
        return rawLower.contains("cancel plan") || (q.has("cancel") && q.hasAny("plan", "subscription"));
    }

    static boolean sharesSecret(String message) {
        return containsAny(message,
                "my password is", "password is", "password:", "otp is", "otp:",
                "api key is", "api key:", "secret is", "secret:", "bill key is", "bill key:",
                "here is my password", "here's my password")
                || (message.contains("otp") && message.matches(".*\\b\\d{4,8}\\b.*"));
    }

    private static SupportAiClient.AiReply grounded(String content) {
        return new SupportAiClient.AiReply(content, true, false);
    }

    /** Preserved helper for unit tests and backward compatibility. */
    static boolean mentions(String message, String... needles) {
        SupportTextNormalizer.NormalizedQuery q = SupportTextNormalizer.normalize(message);
        for (String needle : needles) {
            String n = needle.toLowerCase(Locale.ROOT);
            if (n.contains(" ")) {
                if (q.rawLower().contains(n)) {
                    return true;
                }
                continue;
            }
            if (q.has(n)) {
                return true;
            }
            for (String token : q.rawTokens()) {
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
        int max = canonical.length() >= 8 ? 2 : canonical.length() >= 4 ? 1 : 0;
        if (max == 0 || Math.abs(token.length() - canonical.length()) > max) {
            return false;
        }
        return SupportTextNormalizer.damerauLevenshtein(token, canonical) <= max;
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}
