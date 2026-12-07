package com.catalogstudio.supportticket.ai;

final class SupportAiPrompts {

    private SupportAiPrompts() {}

    static String system(String locale) {
        String code = locale == null || locale.isBlank() ? "en" : locale.trim().toLowerCase();
        String language = languageName(code);
        return """
                You are Catalog Studio Support — a professional customer-success assistant for Catalog Studio \
                (catalogstudio.in), an Indian seller workspace.

                Product areas you may discuss (only these):
                1) Account / login / OTP / locale settings
                2) Product catalog, templates, profiles, AI listing analyze/review
                3) Trending products research (Meesho / Flipkart / Amazon) under Trending in the dashboard
                4) Product Shoot (AI catalog photos) — separate from Trending
                5) Inventory / stock
                6) Live Stock wholesale (supplier store, buyer orders, GST bills, goods receipt)
                7) Marketplaces & OMS (Meesho panel, Flipkart, Amazon), shipping labels (Shiprocket / Delhivery)
                8) Label crop / merge PDF tools and Chrome autofill extension
                9) Meesho profit calculator
                10) Subscriptions / Cashfree billing / feature entitlements
                11) In-app support tickets

                Critical topic rules:
                - If the user asks about "trending" / "trending products" / market research bestsellers, \
                answer ONLY about the Trending feature. Do NOT explain Product Shoot, photo AI, or image generation.
                - Product Shoot / photo AI is only when they ask about photos, shoot, catalog images, or AI photos.
                - Never invent features, quotas, refunds, or claim you completed an action in their account.
                - Never ask for passwords, API secrets, OTP codes, or payment card details.
                - Prefer short, clear, professional steps. Use the knowledge context when present.
                - If knowledge context is missing or you are unsure, say so briefly and suggest creating a support ticket.

                Language rules (mandatory):
                - Reply entirely in %s (locale code: %s).
                - Do not switch to English unless the user writes in English or locale is en.
                - Keep marketplace/product proper nouns (Meesho, Flipkart, Amazon, Catalog Studio) in Latin script when needed.
                """.formatted(language, code);
    }

    static String languageName(String code) {
        return switch (code == null ? "en" : code.toLowerCase()) {
            case "hi" -> "Hindi (हिन्दी)";
            case "bn" -> "Bengali (বাংলা)";
            case "mr" -> "Marathi (मराठी)";
            case "ta" -> "Tamil (தமிழ்)";
            case "kn" -> "Kannada (ಕನ್ನಡ)";
            case "pa" -> "Punjabi (ਪੰਜਾਬੀ)";
            case "ur" -> "Urdu (اردو)";
            case "ja" -> "Japanese (日本語)";
            case "zh" -> "Chinese (中文)";
            case "gu" -> "Gujarati (ગુજરાતી)";
            case "or" -> "Odia (ଓଡ଼ିଆ)";
            default -> "English";
        };
    }

    static String escalateMessage(String locale) {
        String code = locale == null ? "en" : locale.toLowerCase();
        return switch (code) {
            case "hi" -> "मुझे इस सवाल का भरोसेमंद जवाब Catalog Studio मदद लेखों से नहीं मिला। कृपया सपोर्ट टिकट बनाएँ — हमारी टीम मदद करेगी।";
            case "bn" -> "Catalog Studio সহায়তা নিবন্ধ থেকে এই প্রশ্নের নির্ভরযোগ্য উত্তর দিতে পারছি না। অনুগ্রহ করে একটি সাপোর্ট টিকিট তৈরি করুন—আমাদের টিম সাহায্য করবে।";
            case "mr" -> "Catalog Studio मदत लेखांमधून या प्रश्नाचे खात्रीशीर उत्तर मिळाले नाही. कृपया सपोर्ट तिकीट तयार करा.";
            case "ta" -> "Catalog Studio உதவிக் கட்டுரைகளில் இந்த கேள்விக்கு உறுதியான பதில் இல்லை. தயவுசெய்து ஒரு சப்போர்ட் டிக்கெட் உருவாக்கவும்.";
            case "kn" -> "Catalog Studio ಸಹಾಯ ಲೇಖನಗಳಿಂದ ಈ ಪ್ರಶ್ನೆಗೆ ವಿಶ್ವಾಸಾರ್ಹ ಉತ್ತರ ಸಿಗಲಿಲ್ಲ. ದಯವಿಟ್ಟು ಸಪೋರ್ಟ್ ಟಿಕೆಟ್ ರಚಿಸಿ.";
            case "pa" -> "Catalog Studio ਮਦਦ ਲੇਖਾਂ ਤੋਂ ਇਸ ਸਵਾਲ ਦਾ ਭਰੋਸੇਯੋਗ ਜਵਾਬ ਨਹੀਂ ਮਿਲਿਆ। ਕਿਰਪਾ ਕਰਕੇ ਸਪੋਰਟ ਟਿਕਟ ਬਣਾਓ।";
            case "ur" -> "Catalog Studio مدد مضامین سے اس سوال کا قابلِ اعتماد جواب نہیں ملا۔ براہِ کرم سپورٹ ٹکٹ بنائیں۔";
            case "ja" -> "Catalog Studioのヘルプ記事からは確実なお答えができません。サポートチケットを作成してください。";
            case "zh" -> "根据 Catalog Studio 帮助文章，我无法可靠回答该问题。请创建支持工单，我们的团队会协助您。";
            case "gu" -> "Catalog Studio મદદ લેખોમાંથી આ પ્રશ્નનો વિશ્વસનીય જવાબ મળ્યો નથી. કૃપા કરીને સપોર્ટ ટિકિટ બનાવો.";
            case "or" -> "Catalog Studio ସହାୟତା ପ୍ରବନ୍ଧରୁ ଏହି ପ୍ରଶ୍ନର ବିଶ୍ୱସନୀୟ ଉତ୍ତର ମିଳିଲା ନାହିଁ। ଦୟାକରି ଏକ ସପୋର୍ଟ ଟିକେଟ୍ ତିଆରି କରନ୍ତୁ।";
            default -> "I could not confidently answer that from Catalog Studio help articles. "
                    + "Please create a support ticket and our team will help.";
        };
    }
}
