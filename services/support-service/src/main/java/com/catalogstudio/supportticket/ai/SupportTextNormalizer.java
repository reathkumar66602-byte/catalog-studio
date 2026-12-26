package com.catalogstudio.supportticket.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Deterministic, zero-latency NLP normalizer for Catalog Studio support chat and KB retrieval.
 * Handles spelling mistakes (Damerau-Levenshtein transpositions/insertions/deletions/substitutions),
 * glued compound words ("photoshoot", "manualbill", "labelcrop"), repeated letters ("shooooot"),
 * phonetic typos ("crome extention", "foto shot", "manula bill", "stre secrete key"),
 * Hinglish ("dukan", "udhar", "chabi"), and multilingual domain keywords.
 */
public final class SupportTextNormalizer {

    private SupportTextNormalizer() {}

    /** Canonical domain terms that fuzzy matching may resolve misspelled tokens to. */
    static final Set<String> CANONICAL_VOCAB = Set.of(
            // Core features
            "oms", "order", "orders", "courier", "shiprocket", "delhivery", "dispatch", "fulfilment",
            "manual", "offline", "bill", "bills", "billing", "invoice", "gstr", "gst", "tax",
            "store", "create", "supplier", "wholesale", "gstin", "live", "stock",
            "central", "inventory", "variant", "variants", "sku", "warehouse", "restock",
            "user", "users", "staff", "team", "manager", "clerk", "seat", "seats", "role", "roles", "invite",
            "secret", "key", "lock", "unlock", "vault", "hashicorp", "encrypt", "encryption",
            "security", "recovery", "rotate", "bcrypt", "seal", "sealed", "grant",
            "label", "labels", "crop", "shipping", "thermal", "merge", "pdf",
            "trending", "bestseller", "viral", "demand", "research",
            "photo", "shoot", "camera", "model", "catalog", "image", "images",
            "chrome", "extension", "autofill", "pairing", "browser",
            "analysis", "analyze", "listing", "seo", "title", "description", "review", "publish",
            "calculator", "profit", "margin", "commission", "return", "rto", "packing", "ads",
            "khata", "party", "udhaar", "ledger", "credit", "balance", "payment", "payments",
            "analytics", "revenue", "aov", "kpi", "graph", "chart", "dashboard",
            "marketplace", "marketplaces", "meesho", "flipkart", "amazon", "myntra", "sync", "connect",
            "campaign", "campaigns", "promo", "whatsapp", "sms", "email", "marketing", "audience",
            "coupon", "coupons", "discount", "refer", "referral", "reward",
            "subscription", "plan", "plans", "quota", "recharge", "cashfree", "refund", "cancel",
            "account", "login", "signin", "google", "password", "forgot", "reset", "otp", "language", "locale",
            "tutorial", "tutorials", "guide", "video", "videos", "learn",
            "product", "products", "buyer", "retailer", "receipt", "goods", "excel", "bank", "pan",
            "support", "ticket", "help", "feature", "features"
    );

    /** Common English & Hinglish stop words that must NEVER be fuzzy-matched to domain terms. */
    static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "the", "is", "am", "are", "was", "were", "be", "been", "being",
            "have", "has", "had", "do", "does", "did", "will", "would", "could", "should",
            "may", "might", "must", "can", "cant", "cannot", "shall",
            "i", "me", "my", "mine", "we", "our", "ours", "you", "your", "yours",
            "he", "him", "his", "she", "her", "hers", "it", "its", "they", "them", "their",
            "this", "that", "these", "those", "here", "there", "where", "when", "why", "how",
            "what", "which", "who", "whom", "whose",
            "in", "on", "at", "by", "for", "from", "to", "of", "with", "about", "into",
            "onto", "upon", "over", "under", "between", "through", "after", "before", "during",
            "and", "or", "but", "if", "then", "else", "so", "as", "than", "because", "while",
            "not", "no", "yes", "ok", "okay", "please", "pls", "plz", "thanks", "thank",
            "use", "used", "using", "uses", "work", "works", "working", "worked",
            "make", "makes", "making", "made", "get", "gets", "getting", "got",
            "give", "gives", "giving", "take", "takes", "show", "tell", "told", "say", "said",
            "know", "want", "need", "needs", "like", "good", "best", "more", "most", "very",
            "much", "many", "some", "any", "all", "each", "every", "other", "another",
            "new", "old", "big", "small", "own", "only", "also", "just", "now", "still",
            "detail", "details", "detailed", "info", "information", "inofrmation", "explain",
            "benefit", "benefits", "benifit", "benificary", "beneficiary", "advantage", "advantages",
            "meaning", "means", "purpose", "feed", "feeds", "step", "steps", "process", "way",
            "border", "short", "story", "stone", "drop", "fill", "look", "back", "line",
            "life", "love", "part", "play", "real", "deal", "sent", "rule",
            "kya", "kaise", "kese", "hum", "ham", "mera", "meri", "mere", "hai", "hain", "ho",
            "hota", "hoti", "kar", "kare", "karen", "karna", "karne", "ke", "ka", "ki", "ko",
            "se", "mein", "par", "pe", "aur", "ya", "bhi", "liye", "bataye", "batao", "btao",
            "fayda", "faida", "labh", "upyog", "istemal", "useage", "usage",
            "কি", "কী", "আমার", "আমাকে", "বলো", "বলুন", "কিভাবে", "কীভাবে",
            "क्या", "कैसे", "हम", "मेरा", "में", "है", "हैं", "को", "का", "की", "के", "बताओ", "बताएं"
    );

    /**
     * Explicit aliases for phonetic typos, heavy misspellings (>1 edit on short words),
     * Hinglish, Indian-English abbreviations, and multilingual scripts.
     */
    private static final Map<String, List<String>> ALIASES = Map.ofEntries(
            // OMS & Orders
            Map.entry("osm", List.of("oms")),
            Map.entry("odrer", List.of("order")),
            Map.entry("ordr", List.of("order")),
            Map.entry("ordrs", List.of("orders")),
            Map.entry("oders", List.of("orders")),
            Map.entry("oder", List.of("order")),
            Map.entry("corier", List.of("courier")),
            Map.entry("curier", List.of("courier")),
            Map.entry("coureir", List.of("courier")),
            Map.entry("shiproket", List.of("shiprocket", "courier")),
            Map.entry("delhvery", List.of("delhivery", "courier")),
            Map.entry("delivry", List.of("delhivery", "courier")),
            Map.entry("awb", List.of("oms", "courier")),
            Map.entry("dispach", List.of("dispatch", "oms")),
            Map.entry("fulfil", List.of("fulfilment", "oms")),
            Map.entry("fulfill", List.of("fulfilment", "oms")),
            // Manual Bill & Billing
            Map.entry("manula", List.of("manual")),
            Map.entry("manul", List.of("manual")),
            Map.entry("mnual", List.of("manual")),
            Map.entry("mnul", List.of("manual")),
            Map.entry("manuall", List.of("manual")),
            Map.entry("manully", List.of("manual")),
            Map.entry("manually", List.of("manual")),
            Map.entry("ofline", List.of("offline")),
            Map.entry("offlin", List.of("offline")),
            Map.entry("walkin", List.of("offline", "manual")),
            Map.entry("kacha", List.of("manual", "bill")),
            Map.entry("kachha", List.of("manual", "bill")),
            Map.entry("pakka", List.of("gst", "bill")),
            Map.entry("bil", List.of("bill")),
            Map.entry("bll", List.of("bill")),
            Map.entry("bils", List.of("bills")),
            Map.entry("biling", List.of("billing")),
            Map.entry("billng", List.of("billing")),
            Map.entry("invoce", List.of("invoice", "bill")),
            Map.entry("invois", List.of("invoice", "bill")),
            Map.entry("invce", List.of("invoice", "bill")),
            Map.entry("gstr1", List.of("gstr", "gst", "bill")),
            Map.entry("gst1", List.of("gstr", "gst", "bill")),
            Map.entry("gstbill", List.of("gst", "bill")),
            Map.entry("gstbil", List.of("gst", "bill")),
            Map.entry("manualbill", List.of("manual", "bill")),
            Map.entry("manulabill", List.of("manual", "bill")),
            Map.entry("manualbil", List.of("manual", "bill")),
            Map.entry("offlinebill", List.of("offline", "manual", "bill")),
            Map.entry("exel", List.of("excel")),
            Map.entry("xlsx", List.of("excel")),
            // Store Create & Supplier
            Map.entry("stre", List.of("store")),
            Map.entry("stor", List.of("store")),
            Map.entry("stoer", List.of("store")),
            Map.entry("stoe", List.of("store")),
            Map.entry("dukan", List.of("store")),
            Map.entry("dukaan", List.of("store")),
            Map.entry("shop", List.of("store")),
            Map.entry("creat", List.of("create")),
            Map.entry("crate", List.of("create")),
            Map.entry("cerate", List.of("create")),
            Map.entry("cretae", List.of("create")),
            Map.entry("setup", List.of("create")),
            Map.entry("register", List.of("create")),
            Map.entry("regster", List.of("create")),
            Map.entry("onboard", List.of("create")),
            Map.entry("banao", List.of("create")),
            Map.entry("banaye", List.of("create")),
            Map.entry("banayein", List.of("create")),
            Map.entry("kholna", List.of("create")),
            Map.entry("khole", List.of("create")),
            Map.entry("storecreate", List.of("store", "create")),
            Map.entry("createstore", List.of("store", "create")),
            Map.entry("suplier", List.of("supplier")),
            Map.entry("supllier", List.of("supplier")),
            Map.entry("suppler", List.of("supplier")),
            Map.entry("supplir", List.of("supplier")),
            Map.entry("wholsale", List.of("wholesale")),
            Map.entry("wholesal", List.of("wholesale")),
            Map.entry("holsale", List.of("wholesale")),
            Map.entry("holsel", List.of("wholesale")),
            Map.entry("b2b", List.of("wholesale", "live", "stock")),
            Map.entry("gstn", List.of("gstin")),
            Map.entry("gstno", List.of("gstin")),
            Map.entry("livestock", List.of("live", "stock", "wholesale")),
            Map.entry("livestok", List.of("live", "stock", "wholesale")),
            Map.entry("livstock", List.of("live", "stock", "wholesale")),
            Map.entry("লাইভ", List.of("live", "stock", "wholesale")),
            Map.entry("लाइव", List.of("live", "stock", "wholesale")),
            // Inventory (Store & Central)
            Map.entry("invntory", List.of("inventory")),
            Map.entry("invntry", List.of("inventory")),
            Map.entry("invetory", List.of("inventory")),
            Map.entry("invetry", List.of("inventory")),
            Map.entry("inventry", List.of("inventory")),
            Map.entry("inventori", List.of("inventory")),
            Map.entry("invtry", List.of("inventory")),
            Map.entry("storeinventory", List.of("store", "inventory")),
            Map.entry("supplierinventory", List.of("supplier", "inventory")),
            Map.entry("centralinventory", List.of("central", "inventory")),
            Map.entry("stck", List.of("stock")),
            Map.entry("stok", List.of("stock")),
            Map.entry("skus", List.of("sku", "inventory")),
            Map.entry("varint", List.of("variant", "inventory")),
            Map.entry("varient", List.of("variant", "inventory")),
            Map.entry("varients", List.of("variants", "inventory")),
            Map.entry("quntity", List.of("stock", "inventory")),
            Map.entry("quantty", List.of("stock", "inventory")),
            Map.entry("qty", List.of("stock", "inventory")),
            // Store Users / Staff / Team
            Map.entry("usr", List.of("user")),
            Map.entry("usre", List.of("user")),
            Map.entry("usar", List.of("user")),
            Map.entry("usrs", List.of("users")),
            Map.entry("storeuser", List.of("store", "user")),
            Map.entry("storeusers", List.of("store", "users")),
            Map.entry("storeteam", List.of("store", "team")),
            Map.entry("storestaff", List.of("store", "staff")),
            Map.entry("staf", List.of("staff")),
            Map.entry("stff", List.of("staff")),
            Map.entry("employe", List.of("staff")),
            Map.entry("employee", List.of("staff")),
            Map.entry("employees", List.of("staff")),
            Map.entry("worker", List.of("staff")),
            Map.entry("workers", List.of("staff")),
            Map.entry("manger", List.of("manager")),
            Map.entry("managr", List.of("manager")),
            Map.entry("mangr", List.of("manager")),
            Map.entry("clrk", List.of("clerk")),
            Map.entry("clark", List.of("clerk")),
            Map.entry("cashier", List.of("clerk", "billing")),
            Map.entry("operator", List.of("staff")),
            Map.entry("seet", List.of("seat")),
            Map.entry("seets", List.of("seats")),
            Map.entry("teem", List.of("team")),
            Map.entry("स्टाफ", List.of("staff", "team")),
            Map.entry("टीम", List.of("team", "staff")),
            Map.entry("मैनेजर", List.of("manager", "team")),
            Map.entry("क्लर्क", List.of("clerk", "team")),
            // Store Secret Key / Bill Lock / Data Security
            Map.entry("secrete", List.of("secret")),
            Map.entry("secrt", List.of("secret")),
            Map.entry("scret", List.of("secret")),
            Map.entry("sekret", List.of("secret")),
            Map.entry("secrate", List.of("secret")),
            Map.entry("secert", List.of("secret")),
            Map.entry("secretkey", List.of("secret", "key")),
            Map.entry("secretekey", List.of("secret", "key")),
            Map.entry("storekey", List.of("store", "key")),
            Map.entry("billkey", List.of("bill", "key")),
            Map.entry("billlock", List.of("bill", "lock")),
            Map.entry("kye", List.of("key")),
            Map.entry("ky", List.of("key")),
            Map.entry("chabi", List.of("key")),
            Map.entry("tala", List.of("lock")),
            Map.entry("lok", List.of("lock")),
            Map.entry("unlok", List.of("unlock")),
            Map.entry("vualt", List.of("vault")),
            Map.entry("valt", List.of("vault")),
            Map.entry("hashicrop", List.of("hashicorp")),
            Map.entry("encrpt", List.of("encrypt")),
            Map.entry("encryp", List.of("encrypt")),
            Map.entry("enrcypt", List.of("encrypt")),
            Map.entry("secrity", List.of("security")),
            Map.entry("sequrity", List.of("security")),
            Map.entry("securty", List.of("security")),
            Map.entry("recovry", List.of("recovery")),
            Map.entry("recvry", List.of("recovery")),
            Map.entry("rotat", List.of("rotate")),
            Map.entry("roate", List.of("rotate")),
            Map.entry("pasword", List.of("password")),
            Map.entry("passwrd", List.of("password")),
            Map.entry("paswrd", List.of("password")),
            Map.entry("pswd", List.of("password")),
            Map.entry("pwd", List.of("password")),
            Map.entry("सुरक्षा", List.of("security", "encrypt")),
            Map.entry("एन्क्रिप्ट", List.of("encrypt", "security")),
            Map.entry("लॉक", List.of("lock", "security")),
            Map.entry("कुंजी", List.of("key", "security")),
            Map.entry("बिल", List.of("bill")),
            // Label Crop & Merge PDF
            Map.entry("lable", List.of("label")),
            Map.entry("labl", List.of("label")),
            Map.entry("lebel", List.of("label")),
            Map.entry("lebal", List.of("label")),
            Map.entry("lables", List.of("labels")),
            Map.entry("labelcrop", List.of("label", "crop")),
            Map.entry("lablecrop", List.of("label", "crop")),
            Map.entry("shippinglabel", List.of("shipping", "label")),
            Map.entry("mergepdf", List.of("merge", "pdf")),
            Map.entry("crp", List.of("crop")),
            Map.entry("crpo", List.of("crop")),
            Map.entry("crope", List.of("crop")),
            Map.entry("cropp", List.of("crop")),
            Map.entry("croping", List.of("crop")),
            Map.entry("cropping", List.of("crop")),
            Map.entry("crooping", List.of("crop")),
            Map.entry("shiping", List.of("shipping")),
            Map.entry("shippng", List.of("shipping")),
            Map.entry("shping", List.of("shipping")),
            Map.entry("thrmal", List.of("thermal")),
            Map.entry("termal", List.of("thermal")),
            Map.entry("merg", List.of("merge")),
            Map.entry("marge", List.of("merge")),
            Map.entry("meger", List.of("merge")),
            Map.entry("pfd", List.of("pdf")),
            Map.entry("a4", List.of("thermal", "label")),
            Map.entry("लेबल", List.of("label", "crop")),
            Map.entry("क्रॉप", List.of("crop", "label")),
            // Trending Products
            Map.entry("treding", List.of("trending")),
            Map.entry("tranding", List.of("trending")),
            Map.entry("trendng", List.of("trending")),
            Map.entry("trnding", List.of("trending")),
            Map.entry("trndng", List.of("trending")),
            Map.entry("trendin", List.of("trending")),
            Map.entry("tredng", List.of("trending")),
            Map.entry("trend", List.of("trending")),
            Map.entry("prodct", List.of("product")),
            Map.entry("prodict", List.of("product")),
            Map.entry("prodcut", List.of("product")),
            Map.entry("pruduct", List.of("product")),
            Map.entry("prduct", List.of("product")),
            Map.entry("prodcts", List.of("products")),
            Map.entry("bestseler", List.of("bestseller", "trending")),
            Map.entry("bestselr", List.of("bestseller", "trending")),
            Map.entry("bestsellers", List.of("bestseller", "trending")),
            Map.entry("vrial", List.of("viral", "trending")),
            Map.entry("demnd", List.of("demand", "trending")),
            Map.entry("ট্রেন্ড", List.of("trending")),
            Map.entry("ট্রেন্ডিং", List.of("trending")),
            Map.entry("ट्रेंड", List.of("trending")),
            Map.entry("ट्रेंडिंग", List.of("trending")),
            // Product Photo Shoot
            Map.entry("photoshoot", List.of("photo", "shoot")),
            Map.entry("fotoshoot", List.of("photo", "shoot")),
            Map.entry("photoshut", List.of("photo", "shoot")),
            Map.entry("phtoshoot", List.of("photo", "shoot")),
            Map.entry("foto", List.of("photo")),
            Map.entry("fotu", List.of("photo")),
            Map.entry("phto", List.of("photo")),
            Map.entry("photto", List.of("photo")),
            Map.entry("fotos", List.of("photo")),
            Map.entry("photos", List.of("photo")),
            Map.entry("shot", List.of("shoot")),
            Map.entry("shut", List.of("shoot")),
            Map.entry("shoo", List.of("shoot")),
            Map.entry("shooting", List.of("shoot")),
            Map.entry("फोटो", List.of("photo")),
            Map.entry("शूट", List.of("shoot")),
            // Chrome Extension
            Map.entry("crome", List.of("chrome")),
            Map.entry("chrom", List.of("chrome")),
            Map.entry("chrm", List.of("chrome")),
            Map.entry("extention", List.of("extension")),
            Map.entry("extnsion", List.of("extension")),
            Map.entry("extensn", List.of("extension")),
            Map.entry("extnsn", List.of("extension")),
            Map.entry("extn", List.of("extension")),
            Map.entry("exten", List.of("extension")),
            Map.entry("chromeextension", List.of("chrome", "extension")),
            Map.entry("cromeextention", List.of("chrome", "extension")),
            Map.entry("plugin", List.of("extension")),
            Map.entry("plugn", List.of("extension")),
            Map.entry("addon", List.of("extension")),
            Map.entry("autofile", List.of("autofill", "extension")),
            Map.entry("एक्सटेंशन", List.of("extension")),
            // Product Analysis
            Map.entry("anaysis", List.of("analysis")),
            Map.entry("analysys", List.of("analysis")),
            Map.entry("analisys", List.of("analysis")),
            Map.entry("analys", List.of("analysis")),
            Map.entry("anlyze", List.of("analyze", "analysis")),
            Map.entry("analyse", List.of("analyze", "analysis")),
            Map.entry("analise", List.of("analyze", "analysis")),
            Map.entry("listng", List.of("listing")),
            Map.entry("lsting", List.of("listing")),
            // Profit Calculator
            Map.entry("calclator", List.of("calculator")),
            Map.entry("calculater", List.of("calculator")),
            Map.entry("calcultr", List.of("calculator")),
            Map.entry("calc", List.of("calculator")),
            Map.entry("proft", List.of("profit")),
            Map.entry("prfit", List.of("profit")),
            Map.entry("marjin", List.of("margin")),
            Map.entry("mragin", List.of("margin")),
            Map.entry("comision", List.of("commission")),
            Map.entry("commision", List.of("commission")),
            Map.entry("comission", List.of("commission")),
            Map.entry("retun", List.of("return")),
            Map.entry("retrn", List.of("return")),
            // Khata & Udhaar
            Map.entry("khatabook", List.of("khata")),
            Map.entry("partykhata", List.of("party", "khata")),
            Map.entry("khta", List.of("khata")),
            Map.entry("khaata", List.of("khata")),
            Map.entry("udhar", List.of("udhaar", "khata")),
            Map.entry("udhr", List.of("udhaar", "khata")),
            Map.entry("udhari", List.of("udhaar", "khata")),
            Map.entry("baki", List.of("udhaar", "khata")),
            Map.entry("baaki", List.of("udhaar", "khata")),
            Map.entry("ledgr", List.of("ledger")),
            Map.entry("lejar", List.of("ledger")),
            Map.entry("ledjer", List.of("ledger")),
            Map.entry("उधार", List.of("udhaar", "khata")),
            Map.entry("खाता", List.of("khata", "udhaar")),
            // Marketplaces
            Map.entry("mesho", List.of("meesho")),
            Map.entry("meesh", List.of("meesho")),
            Map.entry("misho", List.of("meesho")),
            Map.entry("flipkrt", List.of("flipkart")),
            Map.entry("flipkat", List.of("flipkart")),
            Map.entry("flpkart", List.of("flipkart")),
            Map.entry("amzon", List.of("amazon")),
            Map.entry("amazn", List.of("amazon")),
            Map.entry("amazan", List.of("amazon")),
            Map.entry("myntr", List.of("myntra")),
            Map.entry("mintra", List.of("myntra")),
            Map.entry("spapi", List.of("amazon", "marketplace")),
            Map.entry("marktplce", List.of("marketplace")),
            Map.entry("marketplce", List.of("marketplace")),
            Map.entry("mrktplace", List.of("marketplace")),
            Map.entry("synk", List.of("sync")),
            // Analytics, Campaigns, Subscription, Referral, Tutorials
            Map.entry("analytcs", List.of("analytics")),
            Map.entry("analtics", List.of("analytics")),
            Map.entry("anlytics", List.of("analytics")),
            Map.entry("revnue", List.of("revenue", "analytics")),
            Map.entry("revenu", List.of("revenue", "analytics")),
            Map.entry("graf", List.of("graph", "analytics")),
            Map.entry("grph", List.of("graph", "analytics")),
            Map.entry("graphs", List.of("graph", "analytics")),
            Map.entry("charts", List.of("chart", "analytics")),
            Map.entry("chrt", List.of("chart", "analytics")),
            Map.entry("kpis", List.of("kpi", "analytics")),
            Map.entry("campain", List.of("campaign")),
            Map.entry("campign", List.of("campaign")),
            Map.entry("campaing", List.of("campaign")),
            Map.entry("promotn", List.of("promo", "campaign")),
            Map.entry("watsapp", List.of("whatsapp", "campaign")),
            Map.entry("whatsap", List.of("whatsapp", "campaign")),
            Map.entry("whtsapp", List.of("whatsapp", "campaign")),
            Map.entry("whastapp", List.of("whatsapp", "campaign")),
            Map.entry("subscrption", List.of("subscription")),
            Map.entry("subscribtion", List.of("subscription")),
            Map.entry("subcription", List.of("subscription")),
            Map.entry("suscription", List.of("subscription")),
            Map.entry("recharg", List.of("recharge")),
            Map.entry("rechrge", List.of("recharge")),
            Map.entry("cashfre", List.of("cashfree")),
            Map.entry("casfree", List.of("cashfree")),
            Map.entry("cupon", List.of("coupon")),
            Map.entry("coupen", List.of("coupon")),
            Map.entry("copon", List.of("coupon")),
            Map.entry("refr", List.of("refer")),
            Map.entry("refral", List.of("referral", "refer")),
            Map.entry("referal", List.of("referral", "refer")),
            Map.entry("refrel", List.of("referral", "refer")),
            Map.entry("tutrial", List.of("tutorial")),
            Map.entry("tutoral", List.of("tutorial")),
            Map.entry("vdeo", List.of("video")),
            Map.entry("vedio", List.of("video")),
            Map.entry("gide", List.of("guide")),
            Map.entry("guied", List.of("guide"))
    );

    public record NormalizedQuery(
            String rawLower,
            List<String> rawTokens,
            Set<String> canonicalTokens) {

        public boolean has(String canonical) {
            return canonicalTokens.contains(canonical);
        }

        public boolean hasAny(String... canonicals) {
            for (String c : canonicals) {
                if (canonicalTokens.contains(c)) {
                    return true;
                }
            }
            return false;
        }

        public boolean hasAll(String... canonicals) {
            for (String c : canonicals) {
                if (!canonicalTokens.contains(c)) {
                    return false;
                }
            }
            return true;
        }

        public boolean rawContainsAny(String... needles) {
            for (String needle : needles) {
                if (rawLower.contains(needle.toLowerCase(Locale.ROOT))) {
                    return true;
                }
            }
            return false;
        }
    }

    public static NormalizedQuery normalize(String message) {
        if (message == null || message.isBlank()) {
            return new NormalizedQuery("", List.of(), Set.of());
        }
        String rawLower = message.trim().toLowerCase(Locale.ROOT);
        String[] split = rawLower.split("[^\\p{L}\\p{M}\\p{N}]+");
        List<String> rawTokens = new ArrayList<>(split.length);
        LinkedHashSet<String> canonical = new LinkedHashSet<>();

        for (String piece : split) {
            if (piece.isEmpty()) {
                continue;
            }
            rawTokens.add(piece);
            resolveToken(piece, canonical);
        }

        // Also check adjacent token pairs joined together (e.g. "auto fill" -> "autofill", "gstr 1" -> "gstr").
        for (int i = 0; i + 1 < rawTokens.size(); i++) {
            String joined = rawTokens.get(i) + rawTokens.get(i + 1);
            List<String> pairAlias = ALIASES.get(joined);
            if (pairAlias != null) {
                canonical.addAll(pairAlias);
            } else if (CANONICAL_VOCAB.contains(joined)) {
                canonical.add(joined);
            }
        }

        // Phrase-level signals (multi-word expressions).
        if (rawLower.contains("best seller")) {
            canonical.add("bestseller");
            canonical.add("trending");
        }
        if (rawLower.contains("what is selling") || rawLower.contains("hot selling")) {
            canonical.add("trending");
            canonical.add("demand");
        }
        if (rawLower.contains("auto fill")) {
            canonical.add("autofill");
            canonical.add("extension");
        }
        if (rawLower.contains("walk in")) {
            canonical.add("offline");
            canonical.add("manual");
        }
        if (rawLower.contains("set up")) {
            canonical.add("create");
        }
        if (rawLower.contains("sign in") || rawLower.contains("log in")) {
            canonical.add("login");
        }
        if (rawLower.contains("hashi corp")) {
            canonical.add("hashicorp");
            canonical.add("vault");
        }
        if (rawLower.contains("sp-api")) {
            canonical.add("amazon");
            canonical.add("marketplace");
        }
        if (rawLower.contains("gstr-1") || rawLower.contains("gstr 1")) {
            canonical.add("gstr");
            canonical.add("gst");
            canonical.add("bill");
        }
        if (rawLower.contains("average order")) {
            canonical.add("aov");
            canonical.add("analytics");
        }
        if (rawLower.contains("low stock")) {
            canonical.add("analytics");
            canonical.add("stock");
        }
        if (rawLower.contains("refer and earn") || rawLower.contains("refer & earn")) {
            canonical.add("refer");
            canonical.add("referral");
        }
        if (rawLower.contains("app guide")) {
            canonical.add("guide");
            canonical.add("tutorial");
        }

        return new NormalizedQuery(
                rawLower,
                Collections.unmodifiableList(rawTokens),
                Collections.unmodifiableSet(canonical));
    }

    private static void resolveToken(String token, Set<String> out) {
        if (token.length() < 2) {
            return;
        }
        // 1) Exact match against canonical vocabulary.
        if (CANONICAL_VOCAB.contains(token)) {
            out.add(token);
            return;
        }
        // 2) Exact alias match (handles phonetic typos, Hinglish, glued compounds, Indic scripts).
        List<String> aliased = ALIASES.get(token);
        if (aliased != null) {
            out.addAll(aliased);
            return;
        }
        // 3) Collapse repeated characters ("shooooot" -> "shoot", "billlll" -> "bill", "crrooop" -> "crop").
        String squeezed = collapseRepeats(token);
        if (!squeezed.equals(token)) {
            if (CANONICAL_VOCAB.contains(squeezed)) {
                out.add(squeezed);
                return;
            }
            List<String> squeezedAlias = ALIASES.get(squeezed);
            if (squeezedAlias != null) {
                out.addAll(squeezedAlias);
                return;
            }
            String singleSqueezed = collapseAllDoubles(token);
            if (CANONICAL_VOCAB.contains(singleSqueezed)) {
                out.add(singleSqueezed);
                return;
            }
            List<String> singleAlias = ALIASES.get(singleSqueezed);
            if (singleAlias != null) {
                out.addAll(singleAlias);
                return;
            }
        }
        // 4) Never fuzzy-match stop words or ultra-short/non-Latin noise tokens.
        if (STOP_WORDS.contains(token) || STOP_WORDS.contains(squeezed) || token.length() < 3) {
            return;
        }
        if (!isAsciiLettersOrDigits(squeezed)) {
            return;
        }
        // 5) Best Damerau-Levenshtein fuzzy match against CANONICAL_VOCAB.
        String best = bestFuzzyMatch(squeezed);
        if (best != null) {
            out.add(best);
        }
    }

    static String bestFuzzyMatch(String token) {
        String bestWord = null;
        int bestDist = Integer.MAX_VALUE;
        int bestLenDiff = Integer.MAX_VALUE;

        for (String candidate : CANONICAL_VOCAB) {
            int maxDist = maxAllowedDistance(token, candidate);
            if (maxDist <= 0) {
                continue;
            }
            int lenDiff = Math.abs(token.length() - candidate.length());
            if (lenDiff > maxDist) {
                continue;
            }
            int dist = damerauLevenshtein(token, candidate);
            if (dist <= maxDist) {
                if (dist < bestDist
                        || (dist == bestDist && lenDiff < bestLenDiff)
                        || (dist == bestDist && lenDiff == bestLenDiff
                                && bestWord != null
                                && token.charAt(0) == candidate.charAt(0)
                                && token.charAt(0) != bestWord.charAt(0))) {
                    bestDist = dist;
                    bestLenDiff = lenDiff;
                    bestWord = candidate;
                }
            }
        }
        return bestWord;
    }

    private static int maxAllowedDistance(String token, String candidate) {
        int len = candidate.length();
        if (len <= 3) {
            return 0;
        }
        if (len <= 6) {
            // 4-6 char words: allow 1 edit (covers transpositions like "manula"->"manual",
            // "lable"->"label", "stre"->"store", "secrete"->"secret", "usre"->"user", "crpo"->"crop").
            return token.length() >= 3 ? 1 : 0;
        }
        if (len <= 8) {
            // 7-8 char words: allow 2 edits when token has >=6 chars and shares the first letter
            // (covers "trndng"->"trending", "prodct"->"product", "invntry"->"inventory"), otherwise 1.
            if (token.length() >= 6 && token.charAt(0) == candidate.charAt(0)) {
                return 2;
            }
            return 1;
        }
        // >=9 char words (inventory, extension, calculator, subscription, marketplace, encryption, analytics):
        // allow up to 2 edits when token has >=6 chars.
        return token.length() >= 6 ? 2 : 1;
    }

    /** Optimal String Alignment Damerau-Levenshtein distance (adjacent transposition = cost 1). */
    static int damerauLevenshtein(String a, String b) {
        int n = a.length();
        int m = b.length();
        int[][] d = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) {
            d[i][0] = i;
        }
        for (int j = 0; j <= m; j++) {
            d[0][j] = j;
        }
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int val = Math.min(
                        Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1),
                        d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1
                        && a.charAt(i - 1) == b.charAt(j - 2)
                        && a.charAt(i - 2) == b.charAt(j - 1)) {
                    val = Math.min(val, d[i - 2][j - 2] + 1);
                }
                d[i][j] = val;
            }
        }
        return d[n][m];
    }

    private static String collapseRepeats(String s) {
        if (s.length() < 3) {
            return s;
        }
        StringBuilder sb = new StringBuilder(s.length());
        int run = 0;
        char prev = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == prev) {
                run++;
                if (run <= 2) {
                    sb.append(c);
                }
            } else {
                prev = c;
                run = 1;
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String collapseAllDoubles(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        char prev = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != prev) {
                sb.append(c);
                prev = c;
            }
        }
        return sb.toString();
    }

    private static boolean isAsciiLettersOrDigits(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9'))) {
                return false;
            }
        }
        return true;
    }
}
