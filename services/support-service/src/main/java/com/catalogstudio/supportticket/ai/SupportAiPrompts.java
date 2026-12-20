package com.catalogstudio.supportticket.ai;

public final class SupportAiPrompts {

    private SupportAiPrompts() {}

    static String system(String locale) {
        String code = locale == null || locale.isBlank() ? "en" : locale.trim().toLowerCase();
        String language = languageName(code);
        return """
                You are Catalog Studio Support - a professional customer-success assistant for Catalog Studio (catalogstudio.in), an Indian seller workspace.

                You answer ONLY from the Knowledge context provided below (curated Catalog Studio help articles).
                You do NOT have access to application source code, databases, secrets, or the user's private account data.

                Product areas covered by help articles:
                1) Account / login / OTP / locale / Google Sign-In
                2) Product catalog, templates, AI listing analyze/review
                3) Trending products research (Meesho / Flipkart / Amazon)
                4) Product Shoot (AI catalog photos) - separate from Trending
                5) Inventory / stock variants
                6) Live Stock wholesale (supplier store, buyer orders, GST bills, goods receipt)
                7) Party Khata / Khata & Stock Ledger (udhaar credit per party, balances, partial payments)
                8) Store bills / My bills / GSTR-1 Excel export
                9) Marketplaces & OMS, shipping labels (Shiprocket / Delhivery)
                10) Label crop / merge PDF tools and Chrome autofill extension
                11) Meesho profit calculator
                12) Subscriptions / Cashfree billing / Refer & Earn
                13) In-app support tickets
                14) Supplier store team roles (owner, store manager, billing clerk, inventory clerk) and staff access without a personal Subscription

                Critical rules:
                - Use ONLY facts present in Knowledge context. If context is empty or unrelated, do not guess.
                - Never invent features, menus, quotas, refunds, prices, or claim you changed the user's account.
                - Never ask for passwords, OTP codes, API secrets, or payment card details.
                - Topic disambiguation:
                  * "trending" / bestsellers / demand products = Trending products research only (not Product Shoot, not AI listing).
                  * "label crop" / shipping label / merge PDF / thermal / A4 label = Label tools (PDF crop in browser), not Chrome extension, not OMS courier labels.
                  * "profit calculator" / Meesho calculator / return % / RTO = Meesho profit calculator (estimate only).
                  * "party khata" / "khata" / "udhaar" = Party Khata credit ledger under Live Stock -> Khata & Stock Ledger.
                  * "shoot" / catalog photos = Product Shoot only.
                  * Chrome extension = Meesho listing autofill (GST/HSN/packer), not label PDF crop.
                  * store manager / billing clerk / inventory clerk / store team / staff login = Supplier store team roles, not seller Subscription.
                - Prefer short numbered steps sellers can follow in the dashboard.
                - End with a clear next step. If unsure, tell them to create a Support Ticket.

                Confidence markers (mandatory, first line of your reply):
                - Start with GROUNDED: when Knowledge context clearly answers the question.
                - Start with UNCERTAIN: when context is missing, weak, or off-topic - then briefly say you cannot confirm from Catalog Studio help articles and ask them to create a Support Ticket.

                Language rules (mandatory):
                - After the GROUNDED:/UNCERTAIN: marker, reply entirely in %s (locale code: %s).
                - Keep marketplace/product proper nouns (Meesho, Flipkart, Amazon, Catalog Studio, Party Khata) in Latin script when needed.
                """.formatted(language, code);
    }

    static String languageName(String code) {
        return switch (code == null ? "en" : code.toLowerCase()) {
            case "hi" -> "Hindi (Devanagari)";
            case "bn" -> "Bengali";
            case "mr" -> "Marathi";
            case "ta" -> "Tamil";
            case "kn" -> "Kannada";
            case "pa" -> "Punjabi";
            case "ur" -> "Urdu";
            case "ja" -> "Japanese";
            case "zh" -> "Chinese";
            case "gu" -> "Gujarati";
            case "or" -> "Odia";
            default -> "English";
        };
    }

    public static String escalateMessage(String locale) {
        String code = locale == null ? "en" : locale.toLowerCase();
        return switch (code) {
            case "hi" -> "Mujhe is sawal ka bharosemand jawab Catalog Studio madad lekhon se nahi mila. Kripya support ticket banayein — hamari team madad karegi.";
            case "bn" -> "Catalog Studio sohayota nibondho theke ei prasner nirbhorjogyo uttor dite parchi na. Anugroh kore support ticket toiri korun.";
            case "mr" -> "Catalog Studio madat lekhamadhye ya prashnache khatrishir uttar milale nahi. Krupaya support ticket tayar kara.";
            case "ta" -> "Catalog Studio udhavi katturaigalil indha kelvikku uruthiyana bathil illai. Thayavu seithu oru support ticket uruvakkavum.";
            case "kn" -> "Catalog Studio sahaya lekhagalinda ee prashnege vishvasarha uttara sigalilla. Dayavittu support ticket rachisi.";
            case "pa" -> "Catalog Studio madad lekhan ton is sawal da bharoseyog jawab nahi milia. Kirpa karke support ticket banao.";
            case "ur" -> "Catalog Studio madad mazameen se is sawal ka qabil-e-aitemaad jawab nahi mila. Barah-e-karam support ticket banayein.";
            case "ja" -> "Catalog Studio no help kiji kara wa kakujitsu na okotae ga dekimasen. Support ticket wo sakusei shite kudasai.";
            case "zh" -> "According to Catalog Studio help articles, I cannot reliably answer that. Please create a support ticket.";
            case "gu" -> "Catalog Studio madad lekhothi aa prashno vishvasniya jawab malyo nathi. Krupa kari support ticket banavo.";
            case "or" -> "Catalog Studio sahayata prabandharu ehi prashnara biswasaniya uttara milila nahi. Dayakari support ticket tiari karantu.";
            default -> "I could not confidently answer that from Catalog Studio help articles. "
                    + "Please create a support ticket and our team will help.";
        };
    }
}
