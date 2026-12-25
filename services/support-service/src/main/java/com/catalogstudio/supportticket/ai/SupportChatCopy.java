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
            Map.entry("en", """
                    Trending products is Catalog Studio marketplace research. It shows ranked Flipkart, Amazon, and Meesho listings so you can see what is selling before you source or list. It does not create your catalog, generate AI photos, or place marketplace orders.

                    How to use:
                    1) Open Seller tools → Trending products (/trending). Login + active plan required.
                    2) Choose Flipkart (default), Amazon, or Meesho.
                    3) Pick a category (or All products). Browse 10 listings per page; use Next/Previous for more.
                    4) Each card shows rank, image, title, price/MRP, rating/reviews when available.
                    5) Tap Open listing to view the live marketplace page.

                    Related tools: Product Shoot makes AI catalog photos. Product analysis writes titles from your photos. The profit calculator estimates Meesho margin. If Trending opens Subscription, recharge your plan.
                    """.trim()),
            Map.entry("hi", """
                    Trending products मार्केट रिसर्च है (Product Shoot / AI फोटो नहीं)।

                    1) Seller tools → Trending products खोलें (लॉगिन + सक्रिय प्लान)।
                    2) Flipkart / Amazon / Meesho चुनें।
                    3) कैटेगरी चुनें; हर पेज पर 10 लिस्टिंग; Open listing से मार्केटपेज खोलें।
                    4) कार्ड में रैंक, कीमत, रेटिंग दिख सकती है।

                    Shoot = AI कैटलॉग फोटो। प्लान खत्म हो तो Subscription पर रीचार्ज करें। मदद न मिले तो Support Ticket बनाएं।
                    """.trim()),
            Map.entry("bn", "Trending হলো মার্কেটপ্লেস রিসার্চ (Product Shoot নয়)। Seller tools → Trending products খুলে Flipkart/Amazon/Meesho ও ক্যাটেগরি বেছে নিন; Open listing দিয়ে লাইভ পেজ খুলুন। প্ল্যান না থাকলে Subscription রিচার্জ করুন।"),
            Map.entry("kn", "Trending ಮಾರುಕಟ್ಟೆ ಸಂಶೋಧನೆ (Product Shoot ಅಲ್ಲ). Seller tools → Trending products ತೆರೆಯಿರಿ; Flipkart/Amazon/Meesho ಮತ್ತು ವರ್ಗ ಆಯ್ಕೆ; Open listing ಒತ್ತಿ. ಪ್ಲಾನ್ ಇಲ್ಲದಿದ್ದರೆ Subscription."),
            Map.entry("ta", "Trending சந்தை ஆராய்ச்சி (Product Shoot அல்ல). Seller tools → Trending products திறந்து Flipkart/Amazon/Meesho + வகை தேர்வு; Open listing. திட்டம் இல்லை என்றால் Subscription."),
            Map.entry("mr", "Trending मार्केट रिसर्च आहे (Product Shoot नाही). Seller tools → Trending products उघडा; Flipkart/Amazon/Meesho व श्रेणी निवडा; Open listing. प्लॅन नसेल तर Subscription."),
            Map.entry("gu", "Trending માર્કેટ રિસર્ચ છે (Product Shoot નહીં). Seller tools → Trending products; Flipkart/Amazon/Meesho + કેટેગરી; Open listing. પ્લાન ન હોય તો Subscription."),
            Map.entry("pa", "Trending ਮਾਰਕੀਟ ਰਿਸਰਚ ਹੈ (Product Shoot ਨਹੀਂ). Seller tools → Trending products; Flipkart/Amazon/Meesho + ਕੈਟਾਗਰੀ; Open listing. ਪਲਾਨ ਨਾ ਹੋਵੇ ਤਾਂ Subscription."),
            Map.entry("ur", "Trending مارکیٹ ریسرچ ہے (Product Shoot نہیں). Seller tools → Trending products; Flipkart/Amazon/Meesho + کیٹیگری; Open listing. پلان نہ ہو تو Subscription."),
            Map.entry("or", "Trending ମାର୍କେଟ ରିସର୍ଚ୍ଚ (Product Shoot ନୁହେଁ). Seller tools → Trending products; Flipkart/Amazon/Meesho + କ୍ୟାଟେଗୋରୀ; Open listing."),
            Map.entry("ja", "Trendingは市場調査です（Product Shootではありません）。Seller tools → Trending productsでFlipkart/Amazon/Meeshoとカテゴリを選び、Open listingで店舗ページを開きます。"),
            Map.entry("zh", "Trending 是市场研究（不是 Product Shoot）。打开 Seller tools → Trending products，选择 Flipkart/Amazon/Meesho 与类目，用 Open listing 打开店铺页。")
    );

    static final Map<String, String> LABEL_CROP = Map.ofEntries(
            Map.entry("en", """
                    Label tools crop marketplace shipping-label PDFs (Flipkart, Meesho, Amazon) and can merge PDFs. Processing stays in your browser.

                    Steps:
                    1) Seller tools → Label tools (/tools/labels).
                    2) Open Flipkart / Meesho / Amazon Label Crop.
                    3) Upload one PDF (max 40 MB).
                    4) Choose Label Printer (4×6 thermal) or A4 (up to 4 labels/sheet).
                    5) Optional review/feedback URL adds thank-you + QR pages.
                    6) Click Prepare Shipping Labels and download the cropped PDF.

                    Merge PDF: select 2–40 PDFs (25 MB each), merge in selection order.
                    Not the Chrome extension (Extension autofills Meesho listing fields only).
                    Need recharge / plan for access. Crop wrong? Ticket with marketplace + printer mode + screenshot.
                    """.trim()),
            Map.entry("hi", """
                    Label tools शिपिंग-लेबल PDF क्रॉप करते हैं (Flipkart / Meesho / Amazon)। प्रोसेसिंग आपके ब्राउज़र में रहती है।

                    1) Seller tools → Label tools
                    2) Flipkart / Meesho / Amazon Label Crop खोलें
                    3) एक PDF अपलोड (अधिकतम 40 MB)
                    4) Label Printer (4×6) या A4 चुनें
                    5) Prepare Shipping Labels → डाउनलोड

                    Merge PDF: 2–40 फ़ाइलें। Chrome extension अलग है (Meesho autofill)। प्लान/रीचार्ज ज़रूरी।
                    """.trim()),
            Map.entry("bn", "Label tools শিপিং-লেবেল PDF ক্রপ করে (Flipkart/Meesho/Amazon)। Seller tools → Label tools → PDF আপলোড (৪০ MB) → Label Printer বা A4 → Prepare Shipping Labels। Merge PDF আলাদা। Chrome extension আলাদা (Meesho autofill)।"),
            Map.entry("kn", "Label tools ಶಿಪ್ಪಿಂಗ್-ಲೇಬಲ್ PDF crop ಮಾಡುತ್ತವೆ. Seller tools → Label tools → PDF (40 MB) → Label Printer/A4 → Prepare Shipping Labels. Merge PDF / Chrome extension ಬೇರೆ."),
            Map.entry("ta", "Label tools ஷிப்பிங்-லேபிள் PDF crop செய்யும். Seller tools → Label tools → PDF (40 MB) → Label Printer/A4 → Prepare Shipping Labels. Merge PDF / Chrome extension தனி."),
            Map.entry("mr", "Label tools शिपिंग-लेबल PDF क्रॉप करतात. Seller tools → Label tools → PDF (40 MB) → Label Printer/A4 → Prepare Shipping Labels. Merge PDF / Chrome extension वेगळे."),
            Map.entry("gu", "Label tools શિપિંગ-લેબલ PDF ક્રોપ કરે છે. Seller tools → Label tools. Merge PDF અને Chrome extension અલગ છે."),
            Map.entry("pa", "Label tools ਸ਼ਿਪਿੰਗ-ਲੇਬਲ PDF ਕ੍ਰਾਪ ਕਰਦੇ ਹਨ. Seller tools → Label tools. Merge PDF / Chrome extension ਵੱਖ ਹਨ."),
            Map.entry("ur", "Label tools شپنگ لیبل PDF کراپ کرتے ہیں۔ Seller tools → Label tools. Merge PDF اور Chrome extension الگ ہیں۔"),
            Map.entry("or", "Label tools ଶିପିଂ-ଲେବଲ୍ PDF crop କରେ. Seller tools → Label tools."),
            Map.entry("ja", "Label toolsは配送ラベルPDFを切り抜きます。Seller tools → Label tools。Merge PDFとChrome拡張は別機能です。"),
            Map.entry("zh", "Label tools 裁切物流面单 PDF。打开 Seller tools → Label tools。Merge PDF 与 Chrome 扩展是不同功能。")
    );

    static final Map<String, String> CALCULATOR = Map.ofEntries(
            Map.entry("en", """
                    Meesho profit calculator estimates margins before you list. It does not place Meesho orders.

                    Open: Seller tools → Meesho calculator (/tools/meesho-calculator) or public /calculator.

                    Enter selling price, product cost, GST %, commission %, shipping ₹, packing ₹, ads ₹, daily units.
                    Return and RTO each have a % or ₹ toggle:
                    - Return % = share of selling price; Return ₹ = flat cost per order
                    - RTO % = share of packing; RTO ₹ = flat cost per order
                    GST registered adds ITC back on the GST line.
                    Monthly units = 30 × daily. Buyer price = selling + shipping.

                    Profit ≈ selling − commission − ads − GST − return − product cost − packing − RTO (+ GST if ITC).
                    Menu missing? Check plan feature access. Need help on a SKU? Create a Support Ticket.
                    """.trim()),
            Map.entry("hi", """
                    Meesho profit calculator लिस्टिंग से पहले मार्जिन अनुमान लगाता है (ऑर्डर नहीं लगाता)।

                    खोलें: Seller tools → Meesho calculator या /calculator
                    बेचने की कीमत, लागत, GST%, कमीशन%, शिपिंग, पैकिंग, ऐड्स, दैनिक यूनिट भरें।
                    Return और RTO पर % या ₹ चुन सकते हैं।
                    मासिक यूनिट = 30 × दैनिक। बायर प्राइस = बिक्री + शिपिंग।
                    """.trim()),
            Map.entry("bn", "Meesho profit calculator মার্জিন অনুমান করে (অর্ডার দেয় না)। Seller tools → Meesho calculator। Return/RTO-তে % বা ₹ বেছে নিন। Buyer price = বিক্রয় + শিপিং।"),
            Map.entry("kn", "Meesho profit calculator ಮಾರ್ಜಿನ್ ಅಂದಾಜು (ಆರ್ಡರ್ ಇಡುವುದಿಲ್ಲ). Seller tools → Meesho calculator. Return/RTO ಗೆ % ಅಥವಾ ₹. Buyer price = ಮಾರಾಟ + ಶಿಪ್ಪಿಂಗ್."),
            Map.entry("ta", "Meesho profit calculator மார்ஜின் மதிப்பீடு (ஆர்டர் இடாது). Seller tools → Meesho calculator. Return/RTO-க்கு % அல்லது ₹. Buyer price = விற்பனை + ஷிப்பிங்."),
            Map.entry("mr", "Meesho profit calculator मार्जिन अंदाज (ऑर्डर देत नाही). Seller tools → Meesho calculator. Return/RTO साठी % किंवा ₹. Buyer price = विक्री + शिपिंग."),
            Map.entry("gu", "Meesho profit calculator માર્જિન અંદાજ. Seller tools → Meesho calculator. Return/RTO માટે % અથવા ₹."),
            Map.entry("pa", "Meesho profit calculator ਮਾਰਜਿਨ ਅਨੁਮਾਨ. Seller tools → Meesho calculator. Return/RTO ਲਈ % ਜਾਂ ₹."),
            Map.entry("ur", "Meesho profit calculator مارجن کا اندازہ۔ Seller tools → Meesho calculator۔ Return/RTO کے لیے % یا ₹."),
            Map.entry("or", "Meesho profit calculator ମାର୍ଜିନ୍ ଅନୁମାନ. Seller tools → Meesho calculator."),
            Map.entry("ja", "Meesho利益計算機はマージン見積もりです（注文はしません）。Seller tools → Meesho calculator。Return/RTOは%または₹。"),
            Map.entry("zh", "Meesho 利润计算器用于估算毛利（不下单）。Seller tools → Meesho calculator。Return/RTO 可选 % 或 ₹。")
    );

    static final Map<String, String> PRODUCT_ANALYSIS = Map.ofEntries(
            Map.entry("en", """
                    Product analysis turns your product photos into marketplace listing copy. It does not research trending products and does not crop shipping labels.

                    How to use:
                    1) Open Seller tools → Product analysis (/products/analyze).
                    2) Upload one or more product photos.
                    3) Choose Meesho, Flipkart, or Amazon.
                    4) Catalog Studio generates an SEO title, description, attributes, and category suggestions.
                    5) Review the copy, save it to Products, or open Analysis History for past runs.

                    Each run uses your monthly photo-analysis quota. If the menu is missing, check Subscription.
                    """.trim()),
            Map.entry("hi", "Product analysis आपकी प्रोडक्ट फोटो से Meesho/Flipkart/Amazon लिस्टिंग टाइटल और विवरण बनाता है। Seller tools → Product analysis खोलें, फोटो अपलोड करें, मार्केट चुनें, फिर Products में सेव करें। यह Trending रिसर्च नहीं है।")
    );

    static final Map<String, String> SHOOT = Map.ofEntries(
            Map.entry("en", """
                    Product Shoot prepares AI catalog photos from your garment or product image. It is separate from Trending research and from Product analysis listing copy.

                    How to use:
                    1) Open Seller tools → Shoot (/shoot).
                    2) Upload the product photo and follow the shoot options on that page.
                    3) Download the generated catalog photos for your listing.

                    Shoot uses your plan photo quota. If Shoot is blocked, recharge Subscription.
                    """.trim()),
            Map.entry("hi", "Product Shoot AI कैटलॉग फोटो बनाता है। Seller tools → Shoot खोलें। यह Trending या Product analysis नहीं है।")
    );

    static final Map<String, String> SECURITY = Map.ofEntries(
            Map.entry("en", """
                    Catalog Studio does not use HashiCorp Vault. Store protection works like this:

                    Account locks
                    1) Login passwords are hashed with BCrypt. Staff cannot read the original password.
                    2) PAN, bank account, and marketplace secrets are encrypted. Admin screens show only a masked bank account.

                    Optional bill lock — turn on
                    Bill lock is optional. Turn it on only if you want bill and khata totals hidden until you enter a key. Checkout still works while locked.
                    1) Sign in as the store owner and open Settings → Data security (/settings/security).
                    2) In Optional bill lock, tap Turn on bill lock.
                    3) Catalog Studio shows the store bill key once, plus recovery codes. Copy both and save them offline. Catalog Studio cannot show them again.
                    4) If you leave before confirm, the old key is not shown again. Tap Create a new key before confirm, then save the new key and codes.
                    5) Tick I saved the store bill key and recovery codes offline.
                    6) Paste the bill key to confirm. This only checks that you copied the same key. It does not give the key to Catalog Studio staff.
                    7) Tap Confirm and seal bills. Existing bill and khata totals stay hidden until the key is entered.
                    8) To prove the lock: tap Lock bills now, then open Supplier → Bills. Totals should ask for the key.
                    9) To open bills, PDF, Excel, or GSTR-1: enter the store bill key and tap Unlock bills. After billing work, tap Lock bills now.

                    If you lose the bill key
                    1) If a recovery code is still unused, enter it and tap Use recovery code. Then rotate the key immediately.
                    2) If the key and every recovery code are lost after confirm, Catalog Studio cannot restore sealed bill or khata totals.

                    How to rotate the store bill key
                    Rotate when the key was shared, a recovery code was used, a support grant was used, or the page says Rotate the store bill key now.
                    1) Open Settings → Data security.
                    2) If bills are locked, unlock with the current key. If the key is lost, use a recovery code first.
                    3) Tap Key options.
                    4) If you still have the current key, paste it in Current store bill key.
                    5) After recovery, if the store is still unlocked, tap Rotate key. The lost key is not required.
                    6) Tap Rotate key. Catalog Studio shows a new key and new recovery codes once. Save them offline.
                    7) The old key and old recovery codes stop working at once.

                    Support help
                    Support can explain these steps. Support cannot open sealed totals unless the owner creates a 2-hour support grant. After support finishes, rotate the key. Never paste a password, OTP, or bill key in chat.
                    """.trim()),
            Map.entry("hi", """
                    Catalog Studio HashiCorp Vault इस्तेमाल नहीं करता। स्टोर सुरक्षा इस तरह काम करती है:

                    खाता ताले
                    1) लॉगिन पासवर्ड BCrypt हैश में सेव होता है। स्टाफ मूल पासवर्ड नहीं पढ़ सकता।
                    2) PAN, बैंक खाता और मार्केटप्लेस सीक्रेट एन्क्रिप्ट रहते हैं। एडमिन स्क्रीन केवल मास्क किया बैंक खाता दिखाती है।

                    वैकल्पिक बिल लॉक — चालू करें
                    बिल लॉक वैकल्पिक है। बिल और खाता योग छिपाने हों तभी चालू करें। लॉक रहते भी नई बुकिंग चलती है।
                    1) स्टोर मालिक के रूप में साइन इन करें और सेटिंग्स → डेटा सुरक्षा खोलें (/settings/security)।
                    2) वैकल्पिक बिल लॉक में बिल लॉक चालू करें दबाएँ।
                    3) कैटलॉग स्टूडियो बिल कुंजी और रिकवरी कोड एक बार दिखाता है। दोनों कॉपी कर ऑफ़लाइन सेव करें। ये फिर नहीं दिखेंगे।
                    4) पुष्टि से पहले छोड़ दें तो पुरानी कुंजी फिर नहीं दिखती। पुष्टि से पहले नई कुंजी बनाएँ दबाएँ, फिर नई कुंजी और कोड सेव करें।
                    5) मैंने स्टोर बिल कुंजी और रिकवरी कोड ऑफ़लाइन सेव कर लिए हैं, यह टिक करें।
                    6) पुष्टि के लिए बिल कुंजी पेस्ट करें। यह केवल जाँच है कि आपने वही कुंजी कॉपी की। इससे कुंजी कैटलॉग स्टूडियो स्टाफ को नहीं मिलती।
                    7) पुष्टि करें और बिल बंद करें दबाएँ। पुराने बिल और खाता योग कुंजी डालने तक छिपे रहते हैं।
                    8) लॉक जाँचने के लिए अभी बिल बंद करें दबाएँ, फिर Supplier → Bills खोलें। योग कुंजी माँगेंगे।
                    9) बिल, PDF, Excel या GSTR-1 खोलने के लिए स्टोर बिल कुंजी डालें और बिल खोलें दबाएँ। काम के बाद अभी बिल बंद करें दबाएँ।

                    बिल कुंजी खो जाए
                    1) अगर कोई रिकवरी कोड बचा है तो उसे डालकर रिकवरी कोड इस्तेमाल करें दबाएँ। फिर तुरंत कुंजी बदलें।
                    2) पुष्टि के बाद कुंजी और सभी रिकवरी कोड खो गए तो कैटलॉग स्टूडियो बंद बिल या खाता योग वापस नहीं ला सकता।

                    स्टोर बिल कुंजी कैसे बदलें
                    कुंजी शेयर हुई हो, रिकवरी कोड इस्तेमाल हुआ हो, सपोर्ट ग्रांट इस्तेमाल हुआ हो, या पेज कहे अभी स्टोर बिल कुंजी बदलें, तब बदलें।
                    1) सेटिंग्स → डेटा सुरक्षा खोलें।
                    2) बिल बंद हों तो मौजूदा कुंजी से खोलें। कुंजी खो गई हो तो पहले रिकवरी कोड इस्तेमाल करें।
                    3) कुंजी विकल्प दबाएँ।
                    4) मौजूदा कुंजी हो तो उसे मौजूदा स्टोर बिल कुंजी में पेस्ट करें।
                    5) रिकवरी के बाद स्टोर खुला हो तो कुंजी बदलें दबाएँ। खोई कुंजी ज़रूरी नहीं।
                    6) कुंजी बदलें दबाएँ। नई कुंजी और नए रिकवरी कोड एक बार दिखेंगे। ऑफ़लाइन सेव करें।
                    7) पुरानी कुंजी और पुराने रिकवरी कोड तुरंत बंद हो जाते हैं।

                    सपोर्ट ये कदम समझा सकता है। मालिक 2 घंटे का सपोर्ट ग्रांट न बनाए तो सपोर्ट बंद योग नहीं खोल सकता। सपोर्ट के बाद कुंजी बदलें। चैट में पासवर्ड, OTP या बिल कुंजी न भेजें।
                    """.trim())
    );

    static final Map<String, String> OVERVIEW = Map.ofEntries(
            Map.entry("en", """
                    Catalog Studio help can answer these seller tools:

                    1) Trending products — research ranked Flipkart, Amazon, and Meesho listings (/trending)
                    2) Label crop — crop Flipkart, Meesho, or Amazon shipping-label PDFs (/tools/labels)
                    3) Product analysis — AI titles and descriptions from your photos (/products/analyze)
                    4) Profit calculator — estimate Meesho margin before listing (/tools/meesho-calculator)
                    5) Product Shoot — AI catalog photos (/shoot)
                    6) Live Stock / Party Khata / GST bills — wholesale orders, udhaar, and GSTR-1
                    7) Sales analytics, marketplaces, campaigns, store team, and subscription
                    8) Data security — password hashing, encryption, and the owner bill key

                    Ask a specific question, for example: “What is trending products?”
                    """.trim()),
            Map.entry("hi", "पूछें: Trending products क्या है, Label crop कैसे करें, Product analysis, Profit calculator, Shoot, Live Stock, या डेटा सुरक्षा।")
    );

    static final Map<String, String> ACCOUNT = Map.ofEntries(
            Map.entry("en", """
                    Catalog Studio never shows or emails your original password. Passwords are stored as BCrypt hashes.

                    1) To reset a forgotten password, open Login → Forgot password.
                    2) You can also use Continue with Google on Login or Register.
                    3) Never paste a password, OTP, bill key, or API secret in chat.

                    Open Settings → Data security for the store protection proof.
                    """.trim()),
            Map.entry("hi", "पासवर्ड BCrypt हैश में सेव होता है। भूल गए हों तो Login → Forgot password इस्तेमाल करें। चैट में पासवर्ड या OTP न भेजें।")
    );

    static final Map<String, String> GST_BILLS = Map.ofEntries(
            Map.entry("en", """
                    Wholesale GST bills and GSTR-1 live under Live Stock.

                    Supplier:
                    1) Open Supplier → Bills after an order is billed.
                    2) Download the GST bill PDF.
                    3) Export GSTR-1 Excel from the bills page for the selected period.

                    Buyer:
                    1) Open Live Stock → My bills to download the invoice copy.

                    After the owner confirms a bill key, sealed rupee totals open only with that key. Buyers can still read their own invoice copies.
                    """.trim()),
            Map.entry("hi", "सप्लायर: Supplier → Bills से GST बिल और GSTR-1 Excel लें। बायर: Live Stock → My bills। बिल कुंजी कन्फर्म होने के बाद सील योग मालिक की कुंजी से खुलते हैं।")
    );

    static final Map<String, String> ANALYTICS = Map.ofEntries(
            Map.entry("en", """
                    Sales analytics shows store performance. It is separate from Trending products research.

                    1) Open OMS & Inventory → Sales analytics, or Dashboard KPIs.
                    2) Review 30-day revenue, order count, average order value, marketplace split, and low-stock SKUs.
                    3) Filter by Meesho, Flipkart, Amazon, or Myntra and date range.

                    Trending products (/trending) ranks public marketplace listings. Sales analytics ranks your own orders.
                    """.trim()),
            Map.entry("hi", "Sales analytics आपके ऑर्डर का प्रदर्शन दिखाता है। OMS & Inventory → Sales analytics खोलें। यह Trending products रिसर्च नहीं है।")
    );

    static final Map<String, String> STORE_TEAM = Map.ofEntries(
            Map.entry("en", """
                    Supplier store team lets staff work without the owner's personal seller plan.

                    1) Owner opens Supplier → Store team.
                    2) Invite a store manager, billing clerk, or inventory clerk.
                    3) Staff sign in with their own login and only see the store permissions they were given.

                    Staff cannot read the owner password. Sealed bill totals still need the owner bill key unless the owner issues a 2-hour support grant.
                    """.trim()),
            Map.entry("hi", "Supplier → Store team से मैनेजर, बिलिंग क्लर्क या इन्वेंटरी क्लर्क जोड़ें। स्टाफ अपने लॉगिन से काम करते हैं। सील बिल योग के लिए मालिक की बिल कुंजी चाहिए।")
    );

    static final Map<String, String> MARKETPLACE = Map.ofEntries(
            Map.entry("en", """
                    Marketplace connections sync orders and stock into Catalog Studio OMS.

                    1) Open OMS & Inventory → Marketplaces.
                    2) Connect Meesho, Amazon, Flipkart, or Myntra with the credentials from that seller panel.
                    3) Imported orders appear on Orders / OMS. Inventory updates can push stock back.

                    Never paste marketplace passwords or API secrets in chat. Shipping-label crop is a different tool: Seller tools → Label tools.
                    """.trim()),
            Map.entry("hi", "OMS & Inventory → Marketplaces से Meesho/Amazon/Flipkart/Myntra जोड़ें। चैट में पासवर्ड न भेजें। लेबल क्रॉप अलग टूल है: Seller tools → Label tools।")
    );

    static final Map<String, String> CAMPAIGNS = Map.ofEntries(
            Map.entry("en", """
                    Promo campaigns send WhatsApp, SMS, or email offers to a chosen audience.

                    1) Open Campaigns → Promo Campaigns.
                    2) Create a campaign, pick the channel, and write the message.
                    3) Target by state, city, or shopping interests and preview reach and price.
                    4) Pay with Cashfree. Admin review happens before dispatch. Rejected campaigns are refunded.

                    This is marketing, not Trending product research and not OMS order sync.
                    """.trim()),
            Map.entry("hi", "Campaigns → Promo Campaigns से WhatsApp/SMS/ईमेल कैंपेन बनाएं, ऑडियंस चुनें और Cashfree से भुगतान करें।")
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
