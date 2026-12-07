package com.catalogstudio.supportticket.ai;

import java.util.Map;

/** Localized canned support replies for all dashboard locales (mock / AI fallback). */
final class SupportChatCopy {

    private SupportChatCopy() {}

    static String pick(String locale, Map<String, String> byLocale) {
        String code = locale == null || locale.isBlank() ? "en" : locale.trim().toLowerCase();
        String exact = byLocale.get(code);
        if (exact != null && !exact.isBlank()) {
            return exact;
        }
        return byLocale.getOrDefault("en", "");
    }

    static final Map<String, String> LIVE_STOCK = Map.ofEntries(
            Map.entry("en", """
                    Live Stock is Catalog Studio’s wholesale marketplace.

                    For buyers (retailers):
                    1) Open Live Stock in the dashboard
                    2) Browse stores/products and place an order
                    3) After delivery, confirm goods receipt so inventory is credited

                    For suppliers:
                    1) Open Supplier → Store and verify GSTIN
                    2) Add/publish wholesale products and stock
                    3) Accept, fulfil orders, and download GST bills

                    Your plan must include Live Stock / wholesale access. If a menu is missing, check Subscription or create a support ticket.
                    """.trim()),
            Map.entry("hi", """
                    Live Stock Catalog Studio का होलसेल मार्केटप्लेस है।

                    बायर: Dashboard → Live Stock से प्रोडक्ट देखें, ऑर्डर दें, डिलीवरी के बाद goods receipt कन्फर्म करें।
                    सप्लायर: Supplier → Store में GSTIN वेरिफाई करें, प्रोडक्ट पब्लिश करें, ऑर्डर पूरा करें और GST बिल लें।

                    मेनू न दिखे तो Subscription/फीचर एक्सेस चेक करें।
                    """.trim()),
            Map.entry("bn", """
                    Live Stock হলো Catalog Studio-এর হোলসেল মার্কেটপ্লেস।

                    বায়ার: Dashboard → Live Stock খুলে প্রোডাক্ট দেখুন, অর্ডার দিন, ডেলিভারির পর goods receipt নিশ্চিত করুন।
                    সাপ্লায়ার: Supplier → Store-এ GSTIN যাচাই করুন, প্রোডাক্ট পাবলিশ করুন, অর্ডার fulfil করুন ও GST বিল নিন।

                    মেনু না দেখলে Subscription/ফিচার অ্যাক্সেস চেক করুন।
                    """.trim()),
            Map.entry("kn", """
                    Live Stock Catalog Studio ನ ಹೋಲ್‌ಸೇಲ್ ಮಾರುಕಟ್ಟೆ.

                    ಖರೀದಿದಾರರು: Dashboard → Live Stock ತೆರೆಯಿರಿ, ಉತ್ಪನ್ನ ನೋಡಿ, ಆರ್ಡರ್ ಮಾಡಿ, ಡೆಲಿವರಿ ನಂತರ goods receipt ದೃಢೀಕರಿಸಿ.
                    ಪೂರೈಕೆದಾರರು: Supplier → Store ನಲ್ಲಿ GSTIN ಪರಿಶೀಲಿಸಿ, ಉತ್ಪನ್ನ ಪ್ರಕಟಿಸಿ, ಆರ್ಡರ್ ಪೂರೈಸಿ, GST ಬಿಲ್ ತೆಗೆದುಕೊಳ್ಳಿ.

                    ಮೆನು ಕಾಣದಿದ್ದರೆ Subscription/ಫೀಚರ್ ಆಕ್ಸೆಸ್ ಪರಿಶೀಲಿಸಿ.
                    """.trim()),
            Map.entry("ta", """
                    Live Stock என்பது Catalog Studio மொத்த விற்பனை சந்தை.

                    வாங்குபவர்: Dashboard → Live Stock திறந்து பொருட்களைப் பார்த்து ஆர்டர் செய்யவும்; டெலிவரிக்குப் பிறகு goods receipt உறுதிப்படுத்தவும்.
                    சப்ளையர்: Supplier → Store-இல் GSTIN சரிபார்த்து பொருட்களை வெளியிட்டு ஆர்டர்களை நிறைவேற்றி GST பில் பெறவும்.

                    மெனு இல்லையெனில் Subscription/அனுமதியை சரிபார்க்கவும்.
                    """.trim()),
            Map.entry("mr", """
                    Live Stock हे Catalog Studio चे होलसेल मार्केटप्लेस आहे.

                    खरेदीदार: Dashboard → Live Stock उघडा, उत्पादने पहा, ऑर्डर द्या, डिलिव्हरीनंतर goods receipt कन्फर्म करा.
                    पुरवठादार: Supplier → Store मध्ये GSTIN पडताळा, उत्पादने प्रकाशित करा, ऑर्डर पूर्ण करा आणि GST बिल घ्या.

                    मेनू दिसत नसेल तर Subscription/फीचर ऍक्सेस तपासा.
                    """.trim()),
            Map.entry("gu", """
                    Live Stock એ Catalog Studioનું હોલસેલ માર્કેટપ્લેસ છે.

                    ખરીદનાર: Dashboard → Live Stock ખોલો, પ્રોડક્ટ જુઓ, ઓર્ડર આપો, ડિલિવરી પછી goods receipt કન્ફર્મ કરો.
                    સપ્લાયર: Supplier → Storeમાં GSTIN વેરિફાય કરો, પ્રોડક્ટ પબ્લિશ કરો, ઓર્ડર પૂર્ણ કરો અને GST બિલ લો.

                    મેનૂ ન દેખાય તો Subscription/ફીચર ઍક્સેસ તપાસો.
                    """.trim()),
            Map.entry("pa", """
                    Live Stock Catalog Studio ਦਾ ਹੋਲਸੇਲ ਮਾਰਕੀਟਪਲੇਸ ਹੈ।

                    ਖਰੀਦਦਾਰ: Dashboard → Live Stock ਖੋਲ੍ਹੋ, ਉਤਪਾਦ ਵੇਖੋ, ਆਰਡਰ ਦਿਓ, ਡਿਲੀਵਰੀ ਤੋਂ ਬਾਅਦ goods receipt ਪੱਕਾ ਕਰੋ।
                    ਸਪਲਾਇਰ: Supplier → Store ਵਿੱਚ GSTIN ਵੈਰੀਫਾਈ ਕਰੋ, ਉਤਪਾਦ ਪਬਲਿਸ਼ ਕਰੋ, ਆਰਡਰ ਪੂਰੇ ਕਰੋ ਅਤੇ GST ਬਿੱਲ ਲਵੋ।

                    ਮੀਨੂ ਨਾ ਦਿਖੇ ਤਾਂ Subscription/ਫੀਚਰ ਐਕਸੈਸ ਚੈੱਕ ਕਰੋ।
                    """.trim()),
            Map.entry("ur", """
                    Live Stock Catalog Studio کا ہول سیل مارکیٹ پلیس ہے۔

                    خریدار: Dashboard → Live Stock کھولیں، پروڈکٹ دیکھیں، آرڈر دیں، ڈیلیوری کے بعد goods receipt تصدیق کریں۔
                    سپلائر: Supplier → Store میں GSTIN تصدیق کریں، پروڈکٹ پبلش کریں، آرڈر مکمل کریں اور GST بل لیں۔

                    مینو نظر نہ آئے تو Subscription/فیچر ایکسیس چیک کریں۔
                    """.trim()),
            Map.entry("or", """
                    Live Stock Catalog Studio ର ହୋଲସେଲ ମାର୍କେଟପ୍ଲେସ।

                    କ୍ରେତା: Dashboard → Live Stock ଖୋଲନ୍ତୁ, ଉତ୍ପାଦ ଦେଖନ୍ତୁ, ଅର୍ଡର ଦିଅନ୍ତୁ, ଡେଲିଭରୀ ପରେ goods receipt ନିଶ୍ଚିତ କରନ୍ତୁ।
                    ଯୋଗାଣକାରୀ: Supplier → Store ରେ GSTIN ଯାଞ୍ଚ କରନ୍ତୁ, ଉତ୍ପାଦ ପ୍ରକାଶ କରନ୍ତୁ, ଅର୍ଡର ପୂରଣ କରନ୍ତୁ ଏବଂ GST ବିଲ୍ ନିଅନ୍ତୁ।

                    ମେନୁ ନ ଦେଖିଲେ Subscription/ଫିଚର ଆକ୍ସେସ୍ ଯାଞ୍ଚ କରନ୍ତୁ।
                    """.trim()),
            Map.entry("ja", """
                    Live StockはCatalog Studioの卸売マーケットプレイスです。

                    購入者: Dashboard → Live Stockを開き、商品を見て注文し、配達後にgoods receiptを確定します。
                    仕入先: Supplier → StoreでGSTINを確認し、商品を公開、注文を処理し、GST請求書を取得します。

                    メニューがない場合はSubscription/機能アクセスを確認してください。
                    """.trim()),
            Map.entry("zh", """
                    Live Stock 是 Catalog Studio 的批发市场。

                    买家：打开 Dashboard → Live Stock，浏览下单，收货后确认 goods receipt。
                    供应商：在 Supplier → Store 验证 GSTIN，发布商品、履约订单并下载 GST 账单。

                    若看不到菜单，请检查 Subscription/功能权限。
                    """.trim())
    );

    static final Map<String, String> TRENDING = Map.ofEntries(
            Map.entry("en", "Trending in Catalog Studio shows researched marketplace products (Meesho, Flipkart, Amazon). Open Trending, pick a marketplace and category. This is market research — not Product Shoot / photo AI."),
            Map.entry("hi", "Catalog Studio का Trending फीचर Meesho, Flipkart, Amazon पर मांग वाले प्रोडक्ट दिखाता है। Dashboard में Trending खोलें। यह मार्केट रिसर्च है — Product Shoot नहीं।"),
            Map.entry("bn", "Catalog Studio-এর Trending-এ Meesho, Flipkart, Amazon-এর চাহিদাসম্পন্ন পণ্য দেখা যায়। Dashboard-এ Trending খুলুন। এটি মার্কেট রিসার্চ—Product Shoot নয়।"),
            Map.entry("kn", "Catalog Studio Trending Meesho, Flipkart, Amazon ಬೇಡಿಕೆಯ ಉತ್ಪನ್ನಗಳನ್ನು ತೋರಿಸುತ್ತದೆ। Dashboard → Trending ತೆರೆಯಿರಿ। ಇದು ಮಾರುಕಟ್ಟೆ ಸಂಶೋಧನೆ — Product Shoot ಅಲ್ಲ।"),
            Map.entry("ta", "Catalog Studio Trending Meesho, Flipkart, Amazon தேவை பொருட்களைக் காட்டும். Dashboard → Trending திறக்கவும். இது சந்தை ஆராய்ச்சி — Product Shoot அல்ல."),
            Map.entry("mr", "Catalog Studio Trending Meesho, Flipkart, Amazon मागणी उत्पादने दाखवते. Dashboard → Trending उघडा. हे मार्केट रिसर्च आहे — Product Shoot नाही."),
            Map.entry("gu", "Catalog Studio Trending Meesho, Flipkart, Amazon માંગવાળી પ્રોડક્ટ બતાવે છે. Dashboard → Trending ખોલો. આ માર્કેટ રિસર્ચ છે — Product Shoot નહીં."),
            Map.entry("pa", "Catalog Studio Trending Meesho, Flipkart, Amazon ਮੰਗ ਵਾਲੇ ਉਤਪਾਦ ਵਿਖਾਉਂਦਾ ਹੈ। Dashboard → Trending ਖੋਲ੍ਹੋ। ਇਹ ਮਾਰਕੀਟ ਰਿਸਰਚ ਹੈ — Product Shoot ਨਹੀਂ।"),
            Map.entry("ur", "Catalog Studio Trending Meesho, Flipkart, Amazon کی مانگ والے پروڈکٹس دکھاتا ہے۔ Dashboard → Trending کھولیں۔ یہ مارکیٹ ریسرچ ہے — Product Shoot نہیں۔"),
            Map.entry("or", "Catalog Studio Trending Meesho, Flipkart, Amazon ଚାହିଦା ଉତ୍ପାଦ ଦେଖାଏ। Dashboard → Trending ଖୋଲନ୍ତୁ। ଏହା ମାର୍କେଟ ରିସର୍ଚ୍ଚ — Product Shoot ନୁହେଁ।"),
            Map.entry("ja", "Catalog StudioのTrendingはMeesho/Flipkart/Amazonの需要商品を示します。Dashboard → Trendingを開いてください。市場調査でありProduct Shootではありません。"),
            Map.entry("zh", "Catalog Studio 的 Trending 展示 Meesho/Flipkart/Amazon 热门商品。打开 Dashboard → Trending。这是市场研究，不是 Product Shoot。")
    );

    static final Map<String, String> BILLING = Map.ofEntries(
            Map.entry("en", "Plans control Catalog Studio feature access and quotas. Checkout uses the configured billing flow (e.g. Cashfree). I cannot change plans or issue refunds — open a Billing ticket with your payment reference."),
            Map.entry("hi", "प्लान से Catalog Studio फीचर और कोटा नियंत्रित होते हैं। पेमेंट बिलिंग फ्लो (जैसे Cashfree) से होता है। प्लान/रिफंड मैं नहीं कर सकता — Billing टिकट बनाएं।"),
            Map.entry("bn", "প্ল্যান দিয়ে Catalog Studio ফিচার ও কোটা নিয়ন্ত্রিত হয়। বিলিং ফ্লো (যেমন Cashfree) দিয়ে পেমেন্ট হয়। প্ল্যান/রিফান্ড আমি করতে পারি না—Billing টিকিট খুলুন।"),
            Map.entry("kn", "ಯೋಜನೆಗಳು Catalog Studio ವೈಶಿಷ್ಟ್ಯ/ಕೋಟಾ ನಿಯಂತ್ರಿಸುತ್ತವೆ. ಪಾವತಿ Cashfree ಮುಂತಾದ ಬಿಲ್ಲಿಂಗ್ ಮೂಲಕ. ಪ್ಲಾನ್/ರೀಫಂಡ್ ನಾನು ಮಾಡಲಾರೆ — Billing ಟಿಕೆಟ್ ರಚಿಸಿ."),
            Map.entry("ta", "திட்டங்கள் Catalog Studio அம்ச/கோட்டாவை கட்டுப்படுத்துகின்றன. பேமெண்ட் Cashfree போன்ற பில்லிங் மூலம். திட்டம்/பணத்திருப்பம் என்னால் முடியாது — Billing டிக்கெட் உருவாக்கவும்."),
            Map.entry("mr", "प्लॅन Catalog Studio फीचर/कोटा नियंत्रित करतात. पेमेंट Cashfree सारख्या बिलिंगने होते. प्लॅन/रिफंड मी करू शकत नाही — Billing तिकीट तयार करा."),
            Map.entry("gu", "પ્લાન Catalog Studio ફીચર/કોટા નિયંત્રિત કરે છે. પેમેન્ટ Cashfree જેવા બિલિંગથી થાય. પ્લાન/રિફંડ હું કરી શકતો નથી — Billing ટિકિટ બનાવો."),
            Map.entry("pa", "ਪਲਾਨ Catalog Studio ਫੀਚਰ/ਕੋਟਾ ਕੰਟਰੋਲ ਕਰਦੇ ਹਨ। ਭੁਗਤਾਨ Cashfree ਵਰਗੇ ਬਿਲਿੰਗ ਨਾਲ। ਪਲਾਨ/ਰਿਫੰਡ ਮੈਂ ਨਹੀਂ ਕਰ ਸਕਦਾ — Billing ਟਿਕਟ ਬਣਾਓ।"),
            Map.entry("ur", "پلان Catalog Studio فیچر/کوٹا کنٹرول کرتے ہیں۔ ادائیگی Cashfree وغیرہ سے ہوتی ہے۔ پلان/ریفنڈ میں نہیں کر سکتا — Billing ٹکٹ بنائیں۔"),
            Map.entry("or", "ପ୍ଲାନ Catalog Studio ଫିଚର/କୋଟା ନିୟନ୍ତ୍ରଣ କରେ। ପେମେଣ୍ଟ Cashfree ଭଳି ବିଲିଂରୁ। ପ୍ଲାନ/ରିଫଣ୍ଡ ମୁଁ କରିପାରିବି ନାହିଁ — Billing ଟିକେଟ୍ ତିଆରି କରନ୍ତୁ।"),
            Map.entry("ja", "プランがCatalog Studioの機能と枠を制御します。支払いはCashfree等の課金フローです。プラン変更/返金はできません — Billingチケットを作成してください。"),
            Map.entry("zh", "套餐控制 Catalog Studio 功能与额度。支付走已配置的计费流程（如 Cashfree）。我无法改套餐或退款 — 请用付款参考创建 Billing 工单。")
    );

    static final Map<String, String> DOCS_INTRO = Map.ofEntries(
            Map.entry("en", "Here is what Catalog Studio docs say that may help:\n\n"),
            Map.entry("hi", "Catalog Studio सहायता दस्तावेज़ से संबंधित जानकारी:\n\n"),
            Map.entry("bn", "Catalog Studio সহায়তা নথি থেকে প্রাসঙ্গিক তথ্য:\n\n"),
            Map.entry("kn", "Catalog Studio ಸಹಾಯ ದಾಖಲೆಗಳಿಂದ ಸಂಬಂಧಿತ ಮಾಹಿತಿ:\n\n"),
            Map.entry("ta", "Catalog Studio உதவி ஆவணங்களிலிருந்து தொடர்புடைய தகவல்:\n\n"),
            Map.entry("mr", "Catalog Studio मदत दस्तऐवजांमधील संबंधित माहिती:\n\n"),
            Map.entry("gu", "Catalog Studio મદદ દસ્તાવેજોમાંથી સંબંધિત માહિતી:\n\n"),
            Map.entry("pa", "Catalog Studio ਮਦਦ ਦਸਤਾਵੇਜ਼ਾਂ ਤੋਂ ਸਬੰਧਤ ਜਾਣਕਾਰੀ:\n\n"),
            Map.entry("ur", "Catalog Studio مدد دستاویزات سے متعلقہ معلومات:\n\n"),
            Map.entry("or", "Catalog Studio ସହାୟତା ଦସ୍ତାବିଜରୁ ସମ୍ପର୍କିତ ସୂଚନା:\n\n"),
            Map.entry("ja", "Catalog Studioヘルプからの関連情報:\n\n"),
            Map.entry("zh", "来自 Catalog Studio 帮助文档的相关信息：\n\n")
    );

    static final Map<String, String> DOCS_OUTRO = Map.ofEntries(
            Map.entry("en", "\n\nIf this does not answer your question, create a support ticket."),
            Map.entry("hi", "\n\nअगर इससे जवाब न मिले तो सपोर्ट टिकट बनाएं।"),
            Map.entry("bn", "\n\nএতে উত্তর না মিললে একটি সাপোর্ট টিকিট তৈরি করুন।"),
            Map.entry("kn", "\n\nಇದರಿಂದ ಉತ್ತರ ಸಿಗದಿದ್ದರೆ ಸಪೋರ್ಟ್ ಟಿಕೆಟ್ ರಚಿಸಿ."),
            Map.entry("ta", "\n\nஇதனால் பதில் கிடைக்காவிட்டால் சப்போர்ட் டிக்கெட் உருவாக்கவும்."),
            Map.entry("mr", "\n\nयातून उत्तर मिळाले नाही तर सपोर्ट तिकीट तयार करा."),
            Map.entry("gu", "\n\nઆથી જવાબ ન મળે તો સપોર્ટ ટિકિટ બનાવો."),
            Map.entry("pa", "\n\nਇਸ ਤੋਂ ਜਵਾਬ ਨਾ ਮਿਲੇ ਤਾਂ ਸਪੋਰਟ ਟਿਕਟ ਬਣਾਓ।"),
            Map.entry("ur", "\n\nاگر اس سے جواب نہ ملے تو سپورٹ ٹکٹ بنائیں۔"),
            Map.entry("or", "\n\nଏଥିରୁ ଉତ୍ତର ନ ମିଳିଲେ ସପୋର୍ଟ ଟିକେଟ୍ ତିଆରି କରନ୍ତୁ।"),
            Map.entry("ja", "\n\nこれで解決しない場合はサポートチケットを作成してください。"),
            Map.entry("zh", "\n\n如仍未解答，请创建支持工单。")
    );
}
