package com.catalogstudio.supportticket.ai;

import java.util.Map;

/**
 * Comprehensive, enterprise-structured localized support guides for all Catalog Studio features.
 * Each guide covers: What it is, Who uses it, Key benefits, Step-by-step usage, and Related tools.
 */
final class SupportChatCopy {

    private SupportChatCopy() {}

    static String pick(String locale, Map<String, String> byLocale) {
        String code = normalizeCode(locale);
        String exact = byLocale.get(code);
        if (exact != null && !exact.isBlank()) {
            return exact;
        }
        return byLocale.getOrDefault("en", "");
    }

    static boolean hasNativeLocale(String locale, Map<String, String> byLocale) {
        String code = normalizeCode(locale);
        String exact = byLocale.get(code);
        return exact != null && !exact.isBlank();
    }

    private static String normalizeCode(String locale) {
        return locale == null || locale.isBlank() ? "en" : locale.trim().toLowerCase();
    }

    static final Map<String, String> OMS = Map.ofEntries(
            Map.entry("en", """
                    OMS (Order Management System / Order Manager)
                    What it is:
                    OMS is Catalog Studio’s central order dashboard (/orders) that collects and manages marketplace orders from Flipkart, Amazon, Meesho, and Myntra in one place.

                    Who uses it:
                    Multi-channel e-commerce sellers, operations teams, and dispatch staff fulfilling daily online marketplace orders.

                    Key benefits:
                    • One unified screen instead of logging into 4 separate seller panels.
                    • Sync orders and push listing/stock updates across connected marketplaces.
                    • Create courier shipments (Shiprocket, Delhivery, or Manual) and track AWB & label status.
                    • Connected with Central Inventory (/inventory) so stock stays accurate and overselling is reduced.

                    How to use it:
                    1) First connect your seller accounts under OMS & Inventory → Marketplaces (/marketplaces).
                    2) Open OMS & Inventory → Order Manager (/orders).
                    3) Filter orders by channel (ALL, FLIPKART, AMAZON, MEESHO) and click Sync orders.
                    4) Select a courier provider (Shiprocket / Delhivery / Manual) to generate courier shipments and download labels.
                    5) Use listing sync to push variant prices and stock from Central Inventory to your channels.

                    Related tools: For cropping marketplace shipping-label PDFs (4×6 thermal or A4), use Seller tools → Label tools (/tools/labels). For wholesale B2B orders, use Live Stock → Wholesale orders or Supplier → Orders.
                    """.trim()),
            Map.entry("hi", """
                    OMS (ऑर्डर मैनेजमेंट सिस्टम / Order Manager)
                    क्या है:
                    OMS (/orders) एक सेंट्रल डैशबोर्ड है जहाँ Flipkart, Amazon, Meesho और Myntra के सभी मार्केटप्लेस ऑर्डर एक ही जगह दिखते हैं।

                    कौन इस्तेमाल करता है:
                    मल्टी-चैनल ऑनलाइन विक्रेता और डिस्पैच टीम।

                    मुख्य फायदे:
                    • 4 अलग सेलर पैनल खोलने की ज़रूरत नहीं — एक जगह सभी ऑर्डर।
                    • ऑर्डर सिंक, कूरियर बुकिंग (Shiprocket / Delhivery / Manual), AWB और लेबल ट्रैकिंग।
                    • Central Inventory (/inventory) से जुड़ा होने के कारण स्टॉक सटीक रहता है।

                    कैसे इस्तेमाल करें:
                    1) पहले OMS & Inventory → Marketplaces (/marketplaces) में अपना सेलर अकाउंट जोड़ें।
                    2) OMS & Inventory → Order Manager (/orders) खोलें।
                    3) चैनल चुनें (ALL / FLIPKART / AMAZON / MEESHO) और Sync orders दबाएँ।
                    4) कूरियर चुनकर शिपमेंट बनाएं और लेबल डाउनलोड करें।

                    शिपिंग-लेबल PDF क्रॉप करने के लिए Seller tools → Label tools (/tools/labels) इस्तेमाल करें।
                    """.trim())
    );

    static final Map<String, String> MANUAL_BILL = Map.ofEntries(
            Map.entry("en", """
                    Manual Bill (Offline & Walk-in GST Billing)
                    What it is:
                    Manual Bill lets wholesale suppliers create instant GST tax invoices for offline, walk-in, phone, or WhatsApp buyers while automatically deducting sold quantities from the exact same Supplier Inventory used by Live Stock.

                    Who uses it:
                    Wholesale suppliers, shopkeepers, store managers, and billing clerks who sell both offline (shop counter / WhatsApp) and online (Live Stock).

                    Key benefits:
                    • One unified stock: offline sales immediately deduct from live inventory — zero double-entry and no overselling.
                    • Instant professional GST PDF invoice ready to print, download, share on WhatsApp, or auto-email.
                    • Every manual bill automatically appears in Store Bills (/supplier/bills), GSTR-1 Excel export, Party Khata (credit/udhaar), and the Stock Ledger.
                    • Works even when Optional Bill Lock (store secret key) is locked — checkout never stops.

                    How to use it:
                    1) Open Supplier → Supplier Inventory (/supplier/inventory) and click Manual bill.
                    2) Pick products and size/colour variants from your store stock and enter quantities.
                    3) Set the GST % and enter buyer details (add buyer email to send the invoice automatically, or leave blank for offline PDF/WhatsApp sharing).
                    4) Click Create bill, deduct stock & save PDF.
                    5) Download or share the PDF anytime from Supplier → Store Bills (/supplier/bills).

                    Note: Products saved in Supplier Inventory without ticking "Publish to Live Stock online now" can still be billed offline with Manual Bill.
                    """.trim()),
            Map.entry("hi", """
                    Manual Bill (ऑफ़लाइन और वॉक-इन GST बिलिंग)
                    क्या है:
                    Manual Bill से सप्लायर दुकान पर आए ग्राहक, फोन या WhatsApp ऑर्डर का तुरंत GST PDF बिल बना सकते हैं, और बिका हुआ स्टॉक अपने-आप Supplier Inventory से घट जाता है।

                    कौन इस्तेमाल करता है:
                    होलसेल सप्लायर, दुकान मालिक, स्टोर मैनेजर और बिलिंग क्लर्क।

                    मुख्य फायदे:
                    • ऑनलाइन Live Stock और ऑफ़लाइन बिक्री का एक ही स्टॉक — दोहरी एंट्री नहीं।
                    • तुरंत GST PDF बिल तैयार — प्रिंट करें, WhatsApp पर भेजें या ईमेल करें।
                    • हर मैनुअल बिल Store Bills (/supplier/bills), GSTR-1 Excel, Party Khata और Stock Ledger में जुड़ जाता है।
                    • बिल लॉक चालू होने पर भी नया बिल बन सकता है।

                    कैसे इस्तेमाल करें:
                    1) Supplier → Supplier Inventory (/supplier/inventory) खोलें और Manual bill दबाएँ।
                    2) स्टोर स्टॉक से प्रोडक्ट, साइज़/कलर और मात्रा चुनें।
                    3) GST % और ग्राहक विवरण भरें (ईमेल डालें तो बिल ऑटो-ईमेल हो जाएगा)।
                    4) Create bill, deduct stock & save PDF दबाएँ।
                    """.trim())
    );

    static final Map<String, String> STORE_CREATE = Map.ofEntries(
            Map.entry("en", """
                    Create Supplier Store (Wholesale Store Setup)
                    What it is:
                    Supplier Store (/supplier/store) is your verified B2B wholesale storefront on Catalog Studio’s Live Stock marketplace and your back-office for offline Manual Bills, GST billing, Party Khata, and staff management.

                    Who uses it:
                    Manufacturers, wholesalers, distributors, and GST-registered B2B sellers.

                    Key benefits:
                    • Verified 15-digit GSTIN badge builds instant buyer trust; store name locks to your verified GST trade name.
                    • Manage online Live Stock orders and offline walk-in Manual Bills from one store and one inventory.
                    • Built-in GST invoicing, GSTR-1 Excel export, Party Khata (udhaar), store discount coupons, and 3 free staff seats.
                    • Bank account and PAN are encrypted per store, and bank edits are OTP-protected.

                    How to use it (Create your store):
                    1) Activate a Supplier plan under Account → Subscription (/subscription).
                    2) Open Supplier → Supplier Store (/supplier/store).
                    3) Enter your 15-digit GSTIN and verify it (your legal/trade store name and state populate automatically).
                    4) Fill business address, phone, email, default GST %, wholesale categories, and return/exchange policies.
                    5) Add your store bank account details (for buyer invoice payments) and save.
                    6) Next, open Supplier → Supplier Inventory (/supplier/inventory) to add or reuse products, then publish to Live Stock or create Manual Bills.
                    """.trim()),
            Map.entry("hi", """
                    Supplier Store बनाना (होलसेल स्टोर सेटअप)
                    क्या है:
                    Supplier Store (/supplier/store) Catalog Studio पर आपकी वेरिफाइड B2B होलसेल दुकान है, जहाँ से आप Live Stock ऑनलाइन बिक्री, Manual Bill, GST बिलिंग, Party Khata और स्टाफ टीम चलाते हैं।

                    कौन इस्तेमाल करता है:
                    मैन्युफैक्चरर, होलसेलर, डिस्ट्रीब्यूटर और GST-रजिस्टर्ड सप्लायर।

                    मुख्य फायदे:
                    • 15-अंक GSTIN वेरिफिकेशन से खरीदारों का भरोसा बढ़ता है; स्टोर का नाम आपके GST ट्रेड नेम से लॉक होता है।
                    • एक ही स्टोर से ऑनलाइन Live Stock और ऑफ़लाइन Manual Bill दोनों चलें।
                    • GST बिल, GSTR-1 Excel, Party Khata (उधार), कूपन और 3 फ्री स्टाफ सीट शामिल।
                    • बैंक खाता और PAN एन्क्रिप्टेड रहते हैं।

                    कैसे बनाएं:
                    1) Account → Subscription (/subscription) से Supplier प्लान लें।
                    2) Supplier → Supplier Store (/supplier/store) खोलें।
                    3) 15-अंक GSTIN डालकर वेरिफाई करें।
                    4) पता, फोन, ईमेल, डिफ़ॉल्ट GST %, कैटेगरी, रिटर्न/एक्सचेंज पॉलिसी और बैंक विवरण भरकर सेव करें।
                    5) इसके बाद Supplier → Supplier Inventory (/supplier/inventory) में प्रोडक्ट जोड़ें।
                    """.trim())
    );

    static final Map<String, String> STORE_INVENTORY = Map.ofEntries(
            Map.entry("en", """
                    Store Inventory / Supplier Inventory
                    What it is:
                    Supplier Inventory (/supplier/inventory) is your wholesale store’s product and colour/size stock matrix. It powers both online Live Stock listings and offline Manual Bills.

                    Who uses it:
                    Wholesale store owners, Store Managers, and Inventory Clerks.

                    Key benefits:
                    • Reuse already-analyzed products with Search and "Hide already added" — zero extra AI quota needed!
                    • Camera capture auto-closes after each snap (up to 10 photos), and any photo can be removed with its × icon.
                    • Edit Title, Category, MRP, Description, Sizes, Colours, Prices, Stock quantities, and Photos all inside one Edit product screen.
                    • Flexible visibility: keep items offline-only for Manual Bills, Publish to Live Stock online, Remove from Live Stock, or Archive anytime.

                    How to use it:
                    1) Open Supplier → Supplier Inventory (/supplier/inventory) and tap + Add product.
                    2) Either pick an existing item from "Reuse an already-analyzed product" (use Search) OR enter details manually and add up to 10 photos (Upload or Use camera).
                    3) Add size/colour variants with Selling Price (₹), MRP (₹), and Stock quantity.
                    4) Leave "Publish to Live Stock online now" unchecked for offline Manual Bills only, or tick it to sell online on Live Stock immediately.
                    5) To update anything later (size, colour, price, stock, or photos), click Edit on the product card and Save changes.

                    Note: Delete is blocked if a product appears on past bills/orders (to protect invoice history) — use Archive instead. For marketplace stock across Meesho/Flipkart/Amazon/Myntra, see Central Inventory (/inventory).
                    """.trim()),
            Map.entry("hi", """
                    Store Inventory / Supplier Inventory
                    क्या है:
                    Supplier Inventory (/supplier/inventory) आपके होलसेल स्टोर का प्रोडक्ट और साइज़/कलर स्टॉक मैनेजर है। यही ऑनलाइन Live Stock और ऑफ़लाइन Manual Bill दोनों को चलाता है।

                    कौन इस्तेमाल करता है:
                    स्टोर मालिक, Store Manager और Inventory Clerk।

                    मुख्य फायदे:
                    • पहले से एनालाइज़ किए गए प्रोडक्ट Search और "Hide already added" से बिना अतिरिक्त AI कोटा के दोबारा इस्तेमाल करें।
                    • Use camera से फोटो खींचने पर कैमरा अपने-आप बंद होता है (10 फोटो तक), और × आइकन से फोटो हटा सकते हैं।
                    • Edit product में एक ही जगह नाम, साइज़, कलर, कीमत, MRP, स्टॉक और फोटो बदलें।
                    • चाहें तो केवल ऑफ़लाइन Manual Bill के लिए रखें या Live Stock पर ऑनलाइन पब्लिश करें।

                    कैसे इस्तेमाल करें:
                    1) Supplier → Supplier Inventory (/supplier/inventory) खोलें और + Add product दबाएँ।
                    2) "Reuse an already-analyzed product" चुनें या नया प्रोडक्ट + फोटो जोड़ें।
                    3) कलर, साइज़, कीमत, MRP और स्टॉक मात्रा भरें और सेव करें।
                    4) बाद में बदलाव के लिए प्रोडक्ट पर Edit दबाएँ और Save changes करें।
                    """.trim())
    );

    static final Map<String, String> CENTRAL_INVENTORY = Map.ofEntries(
            Map.entry("en", """
                    Central Inventory (Master Warehouse Stock)
                    What it is:
                    Central Inventory (/inventory) is your master warehouse stock and single source of truth across Meesho, Flipkart, Amazon, Myntra, and your Wholesale Store.

                    Who uses it:
                    Multi-channel online sellers, retailers, and fulfillment teams managing SKUs across multiple marketplaces.

                    Key benefits:
                    • Analyze once, sell everywhere: add a product once from Product Shoot or Product Analysis and publish to Central Inventory + multiple marketplaces in one click.
                    • Prevents overselling by keeping one master SKU count across channels.
                    • Wholesale Goods Receipts automatically credit received stock into your Central Inventory after delivery confirmation.
                    • Feeds low-stock alerts directly into Dashboard KPIs and Sales Analytics.

                    How to use it:
                    1) Open OMS & Inventory → Inventory (/inventory) to view or update on-hand quantities for products and variants (SKUs).
                    2) From any Product Review page (/products/:id/review), enter SKU, Size, Colour, Stock, and Price, keep Central Inventory ticked, choose marketplaces (and optionally Wholesale Store), and click Save Stock & Publish.
                    3) When buying wholesale on Live Stock, confirm Goods Receipt under Live Stock → Goods receipt (/live-stock/receipts) to auto-credit stock.

                    Related: For wholesale B2B store stock and offline Manual Bills, use Supplier → Supplier Inventory (/supplier/inventory).
                    """.trim()),
            Map.entry("hi", """
                    Central Inventory (मास्टर वेयरहाउस स्टॉक)
                    क्या है:
                    Central Inventory (/inventory) आपका मास्टर स्टॉक है जो Meesho, Flipkart, Amazon, Myntra और Wholesale Store के लिए सिंगल सोर्स ऑफ ट्रुथ है।

                    कौन इस्तेमाल करता है:
                    मल्टी-चैनल ऑनलाइन सेलर और रिटेलर।

                    मुख्य फायदे:
                    • एक बार Analyze करें, हर चैनल पर पब्लिश करें।
                    • सभी मार्केटप्लेस पर सही स्टॉक संख्या — ओवरसेलिंग से बचाव।
                    • Live Stock पर होलसेल खरीदारी के बाद Goods Receipt कन्फर्म करते ही स्टॉक अपने-आप जुड़ जाता है।

                    कैसे इस्तेमाल करें:
                    1) OMS & Inventory → Inventory (/inventory) खोलें और SKU/वेरिएंट स्टॉक देखें या अपडेट करें।
                    2) Product Review पेज से एक क्लिक में Central Inventory और चुने हुए मार्केटप्लेस पर पब्लिश करें।
                    """.trim())
    );

    static final Map<String, String> STORE_TEAM = Map.ofEntries(
            Map.entry("en", """
                    Store Users / Supplier Store Team & Staff Roles
                    What it is:
                    Store Team (/supplier/team) lets a supplier store owner invite staff with separate logins and role-based permissions. Each store includes 3 staff seats by default (the store owner is NOT counted in those 3 seats).

                    Who uses it:
                    Wholesale store owners who want managers, cashiers/billing clerks, or warehouse staff to run daily operations safely without sharing the owner’s login.

                    Key benefits:
                    • Staff do NOT need to buy a Catalog Studio seller Subscription — they inherit the store owner’s supplier plan automatically.
                    • Strict role-based security — staff only see menus allowed for their role and cannot read the owner password or sealed bill totals without the bill key.
                    • Clear audit trail of who created bills or updated stock.
                    • Need more than 3 staff users? Request extra seats directly from Store Team (Admin sends a quote & payment link, then increases your seat limit).

                    Role permissions:
                    • Store Owner: Full access (profile, inventory, orders, bills, coupons, khata, team management, store deletion).
                    • Store Manager: Edit store profile, inventory, orders, bills, coupons, and Khata & Stock Book (cannot manage team or delete store).
                    • Billing Clerk: View store profile, Store Orders, and Store Bills (cannot edit inventory, coupons, khata, or team).
                    • Inventory Clerk: View store profile, Supplier Inventory, and Khata & Stock Book (cannot open orders, bills, coupons, or team).

                    How to add a store user:
                    1) Sign in as the store owner and open Supplier → Store team (/supplier/team).
                    2) Enter the staff member’s email and select a role (Store manager, Billing clerk, or Inventory clerk).
                    3) Catalog Studio emails them a temporary password & reset link. They set their password and sign in to Dashboard.
                    4) For more than 3 staff seats, click Request extra seats on the Store team page.
                    """.trim()),
            Map.entry("hi", """
                    Store Users / Supplier Store Team और स्टाफ रोल
                    क्या है:
                    Store Team (/supplier/team) से स्टोर मालिक अपने स्टाफ को अलग लॉगिन और रोल के साथ जोड़ सकते हैं। हर स्टोर में 3 स्टाफ सीट डिफ़ॉल्ट मिलती हैं (स्टोर मालिक इन 3 सीट में नहीं गिना जाता)।

                    कौन इस्तेमाल करता है:
                    होलसेल स्टोर मालिक, स्टोर मैनेजर, बिलिंग क्लर्क और इन्वेंटरी क्लर्क।

                    मुख्य फायदे:
                    • स्टाफ को अलग Subscription प्लान खरीदने की ज़रूरत नहीं — मालिक के सप्लायर प्लान से काम चलता है।
                    • हर रोल को केवल उसके काम के मेनू दिखते हैं; मालिक का पासवर्ड सुरक्षित रहता है।
                    • 3 से अधिक स्टाफ चाहिए तो Store team पेज से Extra seat request भेज सकते हैं।

                    रोल अनुमतियाँ:
                    • Store Owner: पूरा नियंत्रण (टीम और स्टोर डिलीट सहित)।
                    • Store Manager: प्रोफाइल, इन्वेंटरी, ऑर्डर, बिल, कूपन और खाता बुक (टीम मैनेज या स्टोर डिलीट नहीं)।
                    • Billing Clerk: स्टोर ऑर्डर और स्टोर बिल।
                    • Inventory Clerk: सप्लायर इन्वेंटरी और खाता/स्टॉक बुक।

                    कैसे जोड़ें:
                    1) स्टोर मालिक लॉगिन करें और Supplier → Store team (/supplier/team) खोलें।
                    2) स्टाफ का ईमेल डालें और रोल चुनें (Store manager / Billing clerk / Inventory clerk)।
                    3) स्टाफ को ईमेल से पासवर्ड सेट करने का लिंक मिलेगा; उसके बाद वे अपने लॉगिन से काम कर सकते हैं।
                    """.trim())
    );

    static final Map<String, String> SECURITY = Map.ofEntries(
            Map.entry("en", """
                    Store Secret Key (Optional Bill Lock) & Data Security
                    What it is:
                    Catalog Studio protects your business with multi-layer encryption and an optional Store Secret Key (Bill Lock) under Settings → Data security (/settings/security). Catalog Studio does not use HashiCorp Vault.

                    Who uses it:
                    Every Catalog Studio seller (automatic account & encryption locks) and privacy-focused store owners who want bill & khata totals sealed with their own offline secret key.

                    Key benefits:
                    • Login passwords are hashed with BCrypt — Catalog Studio staff can never read or email your password.
                    • PAN, bank account, buyer refund account, and marketplace secrets are encrypted per store; admin screens only show masked bank numbers.
                    • With Optional Bill Lock turned on, even Catalog Studio staff cannot see sealed bill or khata rupee totals until you enter your store bill key.
                    • Checkout and new billing keep working smoothly even while bills are locked.

                    Optional bill lock — how to turn on:
                    1) Sign in as the store owner and open Settings → Data security (/settings/security).
                    2) In Optional bill lock, tap Turn on bill lock.
                    3) Catalog Studio shows the store bill key once, plus recovery codes. Copy both and save them offline. Catalog Studio cannot show them again.
                    4) If you leave before confirm, the old key is not shown again. Tap Create a new key before confirm, then save the new key and codes.
                    5) Tick I saved the store bill key and recovery codes offline.
                    6) Paste the bill key to confirm. This only checks that you copied the same key. It does not give the key to Catalog Studio staff.
                    7) Tap Confirm and seal bills. Existing bill and khata totals stay hidden until the key is entered.
                    8) To prove the lock: tap Lock bills now, then open Supplier → Bills. Totals should ask for the key.
                    9) To open bills, PDF, Excel, or GSTR-1: enter the store bill key and tap Unlock bills. After billing work, tap Lock bills now.

                    If you lose the bill key:
                    1) If a recovery code is still unused, enter it and tap Use recovery code. Then rotate the key immediately.
                    2) If the key and every recovery code are lost after confirm, Catalog Studio cannot restore sealed bill or khata totals.

                    How to rotate the store bill key:
                    Rotate when the key was shared, a recovery code was used, a support grant was used, or the page says Rotate the store bill key now.
                    1) Open Settings → Data security.
                    2) If bills are locked, unlock with the current key. If the key is lost, use a recovery code first.
                    3) Tap Key options.
                    4) If you still have the current key, paste it in Current store bill key.
                    5) After recovery, if the store is still unlocked, tap Rotate key. The lost key is not required.
                    6) Tap Rotate key. Catalog Studio shows a new key and new recovery codes once. Save them offline.
                    7) The old key and old recovery codes stop working at once.

                    Support help: Support cannot open sealed totals unless the owner creates a 2-hour support grant. After support finishes, rotate the key. Never paste a password, OTP, or bill key in chat.
                    """.trim()),
            Map.entry("hi", """
                    स्टोर सीक्रेट कुंजी (वैकल्पिक बिल लॉक) और डेटा सुरक्षा
                    Catalog Studio HashiCorp Vault इस्तेमाल नहीं करता। स्टोर सुरक्षा इस तरह काम करती है:

                    खाता ताले और फायदे:
                    1) लॉगिन पासवर्ड BCrypt हैश में सेव होता है। स्टाफ मूल पासवर्ड नहीं पढ़ सकता।
                    2) PAN, बैंक खाता और मार्केटप्लेस सीक्रेट एन्क्रिप्ट रहते हैं। एडमिन स्क्रीन केवल मास्क किया बैंक खाता दिखाती है।
                    3) वैकल्पिक बिल लॉक चालू करने पर बिल और खाता योग आपकी निजी कुंजी के बिना कोई नहीं देख सकता, जबकि नई बिलिंग चलती रहती है।

                    वैकल्पिक बिल लॉक — चालू करें:
                    1) स्टोर मालिक के रूप में साइन इन करें और सेटिंग्स → डेटा सुरक्षा खोलें (/settings/security)।
                    2) वैकल्पिक बिल लॉक में बिल लॉक चालू करें दबाएँ।
                    3) कैटलॉग स्टूडियो बिल कुंजी और रिकवरी कोड एक बार दिखाता है। दोनों कॉपी कर ऑफ़लाइन सेव करें। ये फिर नहीं दिखेंगे।
                    4) पुष्टि से पहले छोड़ दें तो पुरानी कुंजी फिर नहीं दिखती। पुष्टि से पहले नई कुंजी बनाएँ दबाएँ, फिर नई कुंजी और कोड सेव करें।
                    5) मैंने स्टोर बिल कुंजी और रिकवरी कोड ऑफ़लाइन सेव कर लिए हैं, यह टिक करें।
                    6) पुष्टि के लिए बिल कुंजी पेस्ट करें। यह केवल जाँच है कि आपने वही कुंजी कॉपी की। इससे कुंजी कैटलॉग स्टूडियो स्टाफ को नहीं मिलती।
                    7) पुष्टि करें और बिल बंद करें दबाएँ। पुराने बिल और खाता योग कुंजी डालने तक छिपे रहते हैं।
                    8) लॉक जाँचने के लिए अभी बिल बंद करें दबाएँ, फिर Supplier → Bills खोलें। योग कुंजी माँगेंगे।
                    9) बिल, PDF, Excel या GSTR-1 खोलने के लिए स्टोर बिल कुंजी डालें और बिल खोलें दबाएँ। काम के बाद अभी बिल बंद करें दबाएँ।

                    बिल कुंजी खो जाए:
                    1) अगर कोई रिकवरी कोड बचा है तो उसे डालकर रिकवरी कोड इस्तेमाल करें दबाएँ। फिर तुरंत कुंजी बदलें।
                    2) पुष्टि के बाद कुंजी और सभी रिकवरी कोड खो गए तो कैटलॉग स्टूडियो बंद बिल या खाता योग वापस नहीं ला सकता।

                    स्टोर बिल कुंजी कैसे बदलें:
                    1) सेटिंग्स → डेटा सुरक्षा खोलें।
                    2) बिल बंद हों तो मौजूदा कुंजी से खोलें या रिकवरी कोड इस्तेमाल करें।
                    3) कुंजी विकल्प दबाएँ, फिर कुंजी बदलें दबाएँ। नई कुंजी और नए रिकवरी कोड ऑफ़लाइन सेव करें।
                    4) पुरानी कुंजी और पुराने रिकवरी कोड तुरंत बंद हो जाते हैं।

                    सपोर्ट मालिक के 2 घंटे के सपोर्ट ग्रांट के बिना बंद योग नहीं खोल सकता। चैट में पासवर्ड, OTP या बिल कुंजी न भेजें।
                    """.trim())
    );

    static final Map<String, String> LABEL_CROP = Map.ofEntries(
            Map.entry("en", """
                    Shipping Label Crop & Merge PDF (Label tools)
                    What it is:
                    Label tools (/tools/labels) automatically crop marketplace shipping-label PDFs from Flipkart, Meesho, and Amazon so invoices are stripped and labels print cleanly — plus a Merge PDF utility.

                    Who uses it:
                    All Flipkart, Meesho, and Amazon sellers and warehouse packing staff printing daily dispatch labels.

                    Key benefits:
                    • 100% private in-browser processing — your label PDFs are never uploaded to servers for crop or merge.
                    • Saves thermal rolls and A4 paper: choose 4×6 thermal Label Printer OR A4 (up to 4 labels per sheet, 2×2).
                    • Optional store review/feedback URL appends a Thank-you + QR code page after each label to grow customer reviews.
                    • Merge PDF combines 2–40 label PDFs (up to 25 MB each) in selection order into one fast print file.

                    How to use Label Crop:
                    1) Open Seller tools → Label tools (/tools/labels).
                    2) Select Flipkart Label Crop, Meesho Label Crop, or Amazon Label Crop.
                    3) Upload one shipping-label PDF (max 40 MB) downloaded from your marketplace seller panel.
                    4) Pick Label Printer (4×6 thermal) or A4 Printer (up to 4 labels/sheet).
                    5) Optional: paste your store review/feedback URL for thank-you + QR pages.
                    6) Click Prepare Shipping Labels and download the cropped PDF.

                    Important: This is separate from the Chrome extension (which autofills Meesho listing fields) and OMS courier labels. Active plan required; if crop looks off after a marketplace layout change, create a Support Ticket with marketplace name, printer mode, and screenshot.
                    """.trim()),
            Map.entry("hi", """
                    Label Crop और Merge PDF (Label tools)
                    क्या है:
                    Label tools (/tools/labels) Flipkart, Meesho और Amazon के शिपिंग-लेबल PDF को ऑटोमैटिक क्रॉप करते हैं और PDF मर्ज करते हैं।

                    कौन इस्तेमाल करता है:
                    Flipkart, Meesho और Amazon के सभी ऑनलाइन विक्रेता और पैकिंग स्टाफ।

                    मुख्य फायदे:
                    • 100% प्राइवेट — प्रोसेसिंग आपके ब्राउज़र में रहती है, PDF सर्वर पर अपलोड नहीं होता।
                    • पेपर की बचत: 4×6 थर्मल प्रिंटर या A4 (प्रति शीट 4 लेबल) चुनें।
                    • चाहें तो रिव्यू/फीडबैक URL जोड़कर QR थैंक-यू पेज लगाएँ।
                    • Merge PDF से 2–40 PDF (25 MB तक प्रत्येक) एक साथ जोड़ें।

                    कैसे इस्तेमाल करें:
                    1) Seller tools → Label tools (/tools/labels) खोलें।
                    2) Flipkart / Meesho / Amazon Label Crop चुनें।
                    3) एक PDF अपलोड करें (अधिकतम 40 MB)।
                    4) Label Printer (4×6) या A4 चुनें।
                    5) Prepare Shipping Labels दबाएँ और क्रॉप PDF डाउनलोड करें।

                    Chrome extension अलग है (Meesho लिस्टिंग ऑटोफिल के लिए)।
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

    static final Map<String, String> TRENDING = Map.ofEntries(
            Map.entry("en", """
                    Trending Products Research
                    What it is:
                    Trending products (/trending) is Catalog Studio’s marketplace product research feed. It displays ranked bestseller listings from Flipkart, Amazon, and Meesho so you can see what is currently in high demand before you manufacture, source, or list.

                    Who uses it:
                    New and growing e-commerce sellers, product sourcers, and manufacturers choosing winning SKUs.

                    Key benefits:
                    • Reduces dead-stock risk by showing real selling products and price points across categories.
                    • Compare Flipkart, Amazon, and Meesho rankings, prices/MRPs, ratings, and review counts in one workspace.
                    • Saves your last 10 results per marketplace + category for instant revisit without waiting.
                    • Direct Open listing button jumps straight to the live marketplace product page.

                    How to use it:
                    1) Open Seller tools → Trending products (/trending). Login + active plan required.
                    2) Choose a marketplace tab: Flipkart (default), Amazon, or Meesho.
                    3) Pick a category (Kurti/Saree, Men, Kids, Home, Beauty, Electronics, or All products).
                    4) Browse 10 ranked listings per page (use Previous 10 / Show next 10 up to ~200 products).
                    5) Tap Open listing to inspect the live marketplace page.

                    Related tools: Trending is for research only (it does not create listings or AI photos). Use Product Shoot (/shoot) for AI catalog photos, Product analysis (/products/analyze) for SEO titles, and Meesho calculator (/tools/meesho-calculator) to check margins.
                    """.trim()),
            Map.entry("hi", """
                    Trending Products रिसर्च
                    क्या है:
                    Trending products (/trending) मार्केट रिसर्च टूल है जो Flipkart, Amazon और Meesho के टॉप-सेलिंग प्रोडक्ट्स की रैंकिंग दिखाता है (यह Product Shoot या AI फोटो नहीं है)।

                    कौन इस्तेमाल करता है:
                    ऑनलाइन सेलर, मैन्युफैक्चरर और सोर्सिंग टीम जो तय करना चाहते हैं कि क्या बेचें।

                    मुख्य फायदे:
                    • डेड-स्टॉक से बचाव — निवेश से पहले डिमांड, कीमत/MRP और रेटिंग देखें।
                    • एक ही जगह Flipkart, Amazon और Meesho कैटेगरी की तुलना।
                    • अंतिम 10 रिज़ल्ट सेव रहते हैं ताकि दोबारा तेज़ी से देख सकें।

                    कैसे इस्तेमाल करें:
                    1) Seller tools → Trending products (/trending) खोलें (सक्रिय प्लान ज़रूरी)।
                    2) Flipkart / Amazon / Meesho और कैटेगरी चुनें।
                    3) हर पेज पर 10 रैंक की गई लिस्टिंग देखें और Open listing से लाइव पेज खोलें।

                    AI फोटो के लिए Product Shoot (/shoot) और मार्जिन जाँचने के लिए Meesho calculator इस्तेमाल करें।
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

    static final Map<String, String> SHOOT = Map.ofEntries(
            Map.entry("en", """
                    Product Photo Shoot (AI Catalog Photography)
                    What it is:
                    Product Shoot (/shoot) turns a simple phone photo of your garment or product into studio-quality AI catalog photos — ready for Meesho, Flipkart, Amazon, and Live Stock.

                    Who uses it:
                    Apparel, ethnicwear, footwear, and consumer-goods sellers who want high-converting catalog images without paying for photo studios or models.

                    Key benefits:
                    • Saves thousands of rupees and days of waiting compared to traditional model/studio shoots.
                    • Supports both Meesho styled Indian lifestyle backgrounds (Auto, Festive home, Living room, Courtyard) AND pure white RGB 255,255,255 backgrounds for Flipkart & Amazon.
                    • Upload Front, optional Back, or Combo (up to 6 photos) — or snap directly with Use camera.
                    • Seamless 1-click handoff: click "Analyze once → Central Inventory & Channels" right after Shoot to generate SEO listings and publish everywhere.

                    How to use it:
                    1) Open Seller tools → Shoot (/shoot).
                    2) Upload or capture product photo(s) with Use camera (Front, optional Back, or Combo).
                    3) Choose model age and angles (Front, Back, Side, Shop shot).
                    4) Leave Flipkart / Amazon unchecked for styled Meesho Indian lifestyle backgrounds, OR tick Flipkart / Amazon for pure white studio backgrounds.
                    5) Click Generate catalog photos, then download or click Analyze once → Central Inventory & Channels.

                    Note: Shoot uses your active plan’s photo quota. If blocked, recharge under Account → Subscription.
                    """.trim()),
            Map.entry("hi", """
                    Product Photo Shoot (AI कैटलॉग फोटोशूट)
                    क्या है:
                    Product Shoot (/shoot) आपके साधारण मोबाइल फोटो को स्टूडियो-क्वालिटी AI कैटलॉग फोटो में बदल देता है।

                    कौन इस्तेमाल करता है:
                    कपड़े, एथनिक वियर और प्रोडक्ट बेचने वाले ऑनलाइन व होलसेल सेलर।

                    मुख्य फायदे:
                    • मॉडल और स्टूडियो शूट के बड़े खर्च व समय की भारी बचत।
                    • Meesho के लिए भारतीय लाइफस्टाइल बैकग्राउंड (Auto / Festive home / Living room / Courtyard) और Flipkart/Amazon के लिए प्योर व्हाइट (RGB 255,255,255) बैकग्राउंड।
                    • फोटो के तुरंत बाद एक क्लिक में "Analyze once → Central Inventory & Channels" से लिस्टिंग और इन्वेंटरी बनाएं।

                    कैसे इस्तेमाल करें:
                    1) Seller tools → Shoot (/shoot) खोलें।
                    2) फोटो अपलोड करें या Use camera से खींचें (Front / Back / Combo)।
                    3) मॉडल उम्र और एंगल (Front / Back / Side / Shop shot) चुनें।
                    4) Meesho या Flipkart/Amazon बैकग्राउंड चुनें और Generate catalog photos दबाएँ।
                    """.trim())
    );

    static final Map<String, String> EXTENSION = Map.ofEntries(
            Map.entry("en", """
                    Catalog Studio Chrome Extension (Meesho Listing Autofill)
                    What it is:
                    The Catalog Studio Chrome Extension (/extension) is a browser companion that automatically fills Meesho supplier catalog listing forms directly from your Catalog Studio workspace.

                    Who uses it:
                    Meesho sellers and catalog operators uploading new SKUs daily who want fast, error-free listings.

                    Key benefits:
                    • Cuts catalog upload time dramatically by autofilling SEO titles, descriptions, GST, HSN, packer details, keywords, price rules, and packaging dimensions.
                    • Eliminates manual copy-paste typos across bulk catalog uploads.
                    • Secure device pairing key with remote Revoke control from your dashboard + shop-lock protection.
                    • Syncs workspace defaults (price rules, return cut, MRP multiplier, default inventory, packaging size/weight, keywords) automatically.

                    How to set up & use:
                    1) Install the Catalog Studio Chrome extension in Google Chrome.
                    2) Sign in to Catalog Studio and open Seller tools → Extension (/extension).
                    3) Configure your default Price rules, Packaging dimensions/weight, and Keywords, then click Save.
                    4) Click Generate pairing key, copy the key, and paste it into the Chrome extension to pair your browser.
                    5) Open your Meesho supplier catalog upload screen — use the extension to autofill listing fields from Catalog Studio.
                    6) You can view connected Chrome devices and click Revoke anytime from /extension.

                    Important: The Chrome extension is for Meesho listing autofill only — it does NOT crop shipping-label PDFs. Use Seller tools → Label tools (/tools/labels) for shipping-label crop.
                    """.trim()),
            Map.entry("hi", """
                    Catalog Studio Chrome Extension (Meesho लिस्टिंग ऑटोफिल)
                    क्या है:
                    Chrome Extension (/extension) एक ब्राउज़र टूल है जो आपके Catalog Studio वर्कस्पेस से Meesho सेलर पैनल के लिस्टिंग फॉर्म अपने-आप भर देता है।

                    कौन इस्तेमाल करता है:
                    Meesho सेलर और कैटलॉग ऑपरेटर जो रोज़ नए प्रोडक्ट लिस्ट करते हैं।

                    मुख्य फायदे:
                    • टाइटल, विवरण, GST, HSN, पैकर डिटेल्स, प्राइस रूल, पैकेजिंग साइज़ और कीवर्ड ऑटोफिल होने से 80%+ समय बचता है।
                    • कॉपी-पेस्ट की गलतियाँ खत्म होती हैं।
                    • सुरक्षित पेयरिंग की (pairing key) और कभी भी डिवाइस Revoke करने की सुविधा।

                    कैसे इस्तेमाल करें:
                    1) Google Chrome में Catalog Studio एक्सटेंशन इंस्टॉल करें।
                    2) डैशबोर्ड में Seller tools → Extension (/extension) खोलें।
                    3) अपने Price rules, Packaging और Keywords सेव करें।
                    4) Generate pairing key दबाएँ और उस कुंजी को Chrome एक्सटेंशन में पेस्ट करें।
                    5) अब Meesho कैटलॉग अपलोड पेज पर ऑटोफिल इस्तेमाल करें।

                    ध्यान दें: यह एक्सटेंशन शिपिंग-लेबल PDF क्रॉप नहीं करता — उसके लिए Seller tools → Label tools (/tools/labels) इस्तेमाल करें।
                    """.trim())
    );

    static final Map<String, String> PRODUCT_ANALYSIS = Map.ofEntries(
            Map.entry("en", """
                    AI Product Analysis & Listing Generator
                    What it is:
                    Product analysis (/products/analyze) uses AI to inspect your product photos and generate complete marketplace-ready listing data — titles, descriptions, attributes, keywords, and category suggestions.

                    Who uses it:
                    Online sellers and catalog teams listing products on Meesho, Flipkart, Amazon, and Live Stock.

                    Key benefits:
                    • Analyze once, sell everywhere: never re-analyze the same product twice.
                    • Auto-fills product type, category, gender, colour, pattern, material, sleeve, neck, collar, fit, occasion, style, 3–4 SEO titles, keywords, and 4 marketplace descriptions.
                    • From the Review page (/products/:id/review), publish straight to Central Inventory, Wholesale Store, and multiple marketplaces in one click.
                    • Reuse analyzed products anytime inside Supplier Inventory with zero extra AI quota.

                    How to use it:
                    1) Open Seller tools → Product analysis (/products/analyze) — or click "Analyze once" after Product Shoot.
                    2) Upload one or more product photos and pick your SEO style (Meesho, Flipkart, or Amazon).
                    3) Review and edit the generated copy on /products/:id/review, then save to Products or Publish to Inventory & Channels.
                    4) View all past runs under Seller tools → Analysis History (/analysis).

                    Note: Each new analysis uses your monthly photo-analysis quota. Separate from Trending products (/trending) and Label crop (/tools/labels).
                    """.trim()),
            Map.entry("hi", """
                    AI Product Analysis (प्रोडक्ट फोटो से लिस्टिंग जेनरेटर)
                    क्या है:
                    Product analysis (/products/analyze) आपकी प्रोडक्ट फोटो देखकर Meesho, Flipkart और Amazon के लिए SEO टाइटल, विवरण, कीवर्ड और एट्रिब्यूट्स अपने-आप बनाता है।

                    मुख्य फायदे:
                    • एक बार Analyze करें और Central Inventory, Wholesale Store व मार्केटप्लेस पर एक क्लिक में पब्लिश करें।
                    • बाद में Supplier Inventory में बिना अतिरिक्त AI कोटा के दोबारा इस्तेमाल करें।

                    कैसे इस्तेमाल करें:
                    1) Seller tools → Product analysis (/products/analyze) खोलें।
                    2) फोटो अपलोड करें और मार्केटप्लेस चुनें।
                    3) Review पेज पर विवरण जाँचें और Products / Inventory / Channels पर सेव या पब्लिश करें।
                    """.trim())
    );

    static final Map<String, String> CALCULATOR = Map.ofEntries(
            Map.entry("en", """
                    Meesho Profit Calculator
                    What it is:
                    The Meesho profit calculator (/tools/meesho-calculator or public /calculator) estimates real per-order profit, margin %, buyer price, and 30-day monthly profit before you list a SKU. It is a planning tool only — it does not place Meesho orders.

                    Who uses it:
                    Meesho sellers and pricing teams verifying profitability before launching or discounting a product.

                    Key benefits:
                    • Avoids hidden losses by accounting for commission, GST + Input Tax Credit (ITC), shipping, packing, ads, customer Returns, and RTO.
                    • Flexible Return & RTO toggles (% or flat ₹ per order) keep rupee math consistent.
                    • Shows exact Meesho buyer price (selling + shipping) and 30-day revenue/profit projection.

                    How to use it:
                    1) Open Seller tools → Meesho calculator (/tools/meesho-calculator) or public /calculator.
                    2) Select Product category (auto-fills typical shipping, editable) and enter selling price, product cost, GST %, commission %, shipping ₹, packing ₹, ads ₹, and daily units.
                    3) Toggle Return and RTO between % or ₹:
                       - Return % = share of selling price; Return ₹ = flat cost per order
                       - RTO % = share of packing; RTO ₹ = flat cost per order
                    4) Tick "I am GST registered" to add ITC back on the GST line.
                    5) Review Profit ≈ selling − commission − ads − GST − return − product cost − packing − RTO (+ GST if ITC), Margin %, Meesho buyer price (selling + shipping), and Monthly units (30 × daily).
                    """.trim()),
            Map.entry("hi", """
                    Meesho Profit Calculator
                    क्या है:
                    Meesho profit calculator (/tools/meesho-calculator या /calculator) लिस्टिंग से पहले प्रति ऑर्डर और मासिक मार्जिन का सटीक अनुमान लगाता है (यह ऑर्डर नहीं लगाता)।

                    मुख्य फायदे:
                    • कमीशन, GST/ITC, शिपिंग, पैकिंग, ऐड्स, Return और RTO घटाकर असली मुनाफा पता चलता है।
                    • नुकसान वाली कीमत पर लिस्टिंग से बचाव।

                    कैसे इस्तेमाल करें:
                    1) Seller tools → Meesho calculator खोलें।
                    2) बिक्री मूल्य, लागत, GST %, कमीशन %, शिपिंग, पैकिंग, ऐड्स और दैनिक यूनिट भरें।
                    3) Return और RTO के लिए % या ₹ चुनें। मासिक यूनिट = 30 × दैनिक; बायर प्राइस = बिक्री + शिपिंग।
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

    static final Map<String, String> LIVE_STOCK = Map.ofEntries(
            Map.entry("en", """
                    Live Stock (Wholesale B2B Marketplace)
                    What it is:
                    Live Stock (/live-stock) is Catalog Studio’s B2B wholesale marketplace connecting GST-verified wholesale suppliers directly with retailers and resellers.

                    Who uses it:
                    • Retailers & online sellers buying wholesale stock at factory/wholesaler rates.
                    • Manufacturers & wholesalers selling bulk stock online and managing orders/GST bills.

                    Key benefits:
                    • Verified GSTIN suppliers, real-time stock availability, MOQ & tiered pricing, and store discount coupons.
                    • Buyers preview GST bills before ordering, upload payment receipts, and confirm Goods Receipt to auto-credit stock into their Central Inventory.
                    • Suppliers share one unified inventory across Live Stock online orders and offline Manual Bills.

                    How to use it:
                    For buyers (retailers):
                    1) Open Live Stock (/live-stock) and browse verified supplier stores/products.
                    2) Select variants/quantities, preview the bill, apply any store coupon, and place your order.
                    3) Track status under Live Stock → Wholesale orders (/live-stock/orders), pay to the supplier bank account shown on the invoice, and confirm Goods Receipt (/live-stock/receipts) after delivery to credit your inventory.
                    4) Download invoices anytime from Live Stock → My bills (/live-stock/bills).

                    For suppliers:
                    1) Open Supplier → Supplier Store (/supplier/store) and verify your 15-digit GSTIN.
                    2) Add & publish wholesale products under Supplier → Supplier Inventory (/supplier/inventory).
                    3) Accept/fulfil orders under Supplier → Orders (/supplier/orders) and download GST bills & GSTR-1 under Supplier → Bills (/supplier/bills).
                    """.trim()),
            Map.entry("hi", """
                    Live Stock (होलसेल B2B मार्केटप्लेस)
                    क्या है:
                    Live Stock (/live-stock) Catalog Studio का होलसेल मार्केटप्लेस है जो GST-वेरिफाइड सप्लायर को रिटेलर/रीसेलर से सीधे जोड़ता है।

                    बायर (खरीदार):
                    1) Live Stock खोलकर प्रोडक्ट देखें और ऑर्डर दें।
                    2) इनवॉइस पर दिए बैंक खाते में भुगतान कर रसीद अपलोड करें।
                    3) डिलीवरी के बाद Goods receipt कन्फर्म करें — स्टॉक अपने-आप आपकी इन्वेंटरी में जुड़ जाएगा।

                    सप्लायर:
                    1) Supplier → Store में GSTIN वेरिफाई करें।
                    2) Supplier Inventory में प्रोडक्ट पब्लिश करें।
                    3) Supplier Orders से ऑर्डर पूरा करें और Supplier Bills से GST बिल / GSTR-1 लें।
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
                    """.trim()),
            Map.entry("ta", """
                    Live Stock என்பது Catalog Studio மொத்த விற்பனை சந்தை.

                    வாங்குபவர்: Dashboard → Live Stock திறந்து பொருட்களைப் பார்த்து ஆர்டர் செய்யவும்; டெலிவரிக்குப் பிறகு goods receipt உறுதிப்படுத்தவும்.
                    சப்ளையர்: Supplier → Store-இல் GSTIN சரிபார்த்து பொருட்களை வெளியிட்டு ஆர்டர்களை நிறைவேற்றி GST பில் பெறவும்.
                    """.trim()),
            Map.entry("mr", """
                    Live Stock हे Catalog Studio चे होलसेल मार्केटप्लेस आहे.

                    खरेदीदार: Dashboard → Live Stock उघडा, उत्पादने पहा, ऑर्डर द्या, डिलिव्हरीनंतर goods receipt कन्फर्म करा.
                    पुरवठादार: Supplier → Store मध्ये GSTIN पडताळा, उत्पादने प्रकाशित करा, ऑर्डर पूर्ण करा आणि GST बिल घ्या.
                    """.trim()),
            Map.entry("gu", """
                    Live Stock એ Catalog Studioનું હોલસેલ માર્કેટપ્લેસ છે.

                    ખરીદનાર: Dashboard → Live Stock ખોલો, પ્રોડક્ટ જુઓ, ઓર્ડર આપો, ડિલિવરી પછી goods receipt કન્ફર્મ કરો.
                    સપ્લાયર: Supplier → Storeમાં GSTIN વેરિફાય કરો, પ્રોડક્ટ પબ્લિશ કરો, ઓર્ડર પૂર્ણ કરો અને GST બિલ લો.
                    """.trim()),
            Map.entry("pa", """
                    Live Stock Catalog Studio ਦਾ ਹੋਲਸੇਲ ਮਾਰਕੀਟਪਲੇਸ ਹੈ।

                    ਖਰੀਦਦਾਰ: Dashboard → Live Stock ਖੋਲ੍ਹੋ, ਉਤਪਾਦ ਵੇਖੋ, ਆਰਡਰ ਦਿਓ, ਡਿਲੀਵਰੀ ਤੋਂ ਬਾਅਦ goods receipt ਪੱਕਾ ਕਰੋ।
                    ਸਪਲਾਇਰ: Supplier → Store ਵਿੱਚ GSTIN ਵੈਰੀਫਾਈ ਕਰੋ, ਉਤਪਾਦ ਪਬਲਿਸ਼ ਕਰੋ, ਆਰਡਰ ਪੂਰੇ ਕਰੋ ਅਤੇ GST ਬਿੱਲ ਲਵੋ।
                    """.trim()),
            Map.entry("ur", """
                    Live Stock Catalog Studio کا ہول سیل مارکیٹ پلیس ہے۔

                    خریدار: Dashboard → Live Stock کھولیں، پروڈکٹ دیکھیں، آرڈر دیں، ڈیلیوری کے بعد goods receipt تصدیق کریں۔
                    سپلائر: Supplier → Store میں GSTIN تصدیق کریں، پروڈکٹ پبلش کریں، آرڈر مکمل کریں اور GST بل لیں۔
                    """.trim()),
            Map.entry("or", """
                    Live Stock Catalog Studio ର ହୋଲସେଲ ମାର୍କେଟପ୍ଲେସ।

                    କ୍ରେତା: Dashboard → Live Stock ଖୋଲନ୍ତୁ, ଉତ୍ପାଦ ଦେଖନ୍ତୁ, ଅର୍ଡର ଦିଅନ୍ତୁ, ଡେଲିଭରୀ ପରେ goods receipt ନିଶ୍ଚିତ କରନ୍ତୁ।
                    ଯୋଗାଣକାରୀ: Supplier → Store ରେ GSTIN ଯାଞ୍ଚ କରନ୍ତୁ, ଉତ୍ପାଦ ପ୍ରକାଶ କରନ୍ତୁ, ଅର୍ଡର ପୂରଣ କରନ୍ତୁ ଏବଂ GST ବିଲ୍ ନିଅନ୍ତୁ।
                    """.trim()),
            Map.entry("ja", """
                    Live StockはCatalog Studioの卸売マーケットプレイスです。

                    購入者: Dashboard → Live Stockを開き、商品を見て注文し、配達後にgoods receiptを確定します。
                    仕入先: Supplier → StoreでGSTINを確認し、商品を公開、注文を処理し、GST請求書を取得します。
                    """.trim()),
            Map.entry("zh", """
                    Live Stock 是 Catalog Studio 的批发市场。

                    买家：打开 Dashboard → Live Stock，浏览下单，收货后确认 goods receipt。
                    供应商：在 Supplier → Store 验证 GSTIN，发布商品、履约订单并下载 GST 账单。
                    """.trim())
    );

    static final Map<String, String> KHATA = Map.ofEntries(
            Map.entry("en", """
                    Party Khata & Stock Book (Udhaar Credit Ledger)
                    What it is:
                    Party Khata (/supplier/khata) is Catalog Studio’s digital wholesale credit (udhaar) book paired with an immutable Stock Ledger.

                    Who uses it:
                    Wholesale suppliers, store managers, and inventory clerks tracking buyer credit balances and stock movements.

                    Key benefits:
                    • Replaces messy paper khatas and Excel sheets with live party-wise udhaar balances.
                    • Record partial or full payments anytime to keep credit statements accurate.
                    • Stock Ledger tab audits every online order reservation, manual bill deduction, restock, and adjustment.
                    • Supports Optional Bill Lock so sealed rupee totals stay private until unlocked by the owner key.

                    How to use it:
                    1) Open Supplier → Khata & Stock Book (/supplier/khata).
                    2) Under the Khata tab, pick a party (buyer) to inspect their credit bills, payments, and running udhaar balance.
                    3) Record partial or full payments whenever the party pays.
                    4) Switch to the Stock Ledger tab to audit all stock in/out history.
                    """.trim()),
            Map.entry("hi", """
                    Party Khata & Stock Book (उधार खाता और स्टॉक लेजर)
                    क्या है:
                    Party Khata (/supplier/khata) होलसेल सप्लायर्स के लिए डिजिटल उधार खाता बुक और स्टॉक मूवमेंट लेजर है।

                    मुख्य फायदे:
                    • कागज़ के खाते या Excel की जगह हर पार्टी का सटीक उधार बैलेंस।
                    • आंशिक या पूरा भुगतान दर्ज करें।
                    • Stock Ledger टैब में हर ऑनलाइन ऑर्डर, मैनुअल बिल और रीस्टॉक का पूरा रिकॉर्ड।

                    कैसे इस्तेमाल करें:
                    1) Supplier → Khata & Stock Book (/supplier/khata) खोलें।
                    2) Khata टैब में पार्टी चुनकर उधार देखें और पेमेंट दर्ज करें।
                    3) Stock Ledger टैब में स्टॉक हिस्ट्री देखें।
                    """.trim())
    );

    static final Map<String, String> GST_BILLS = Map.ofEntries(
            Map.entry("en", """
                    GST Bills, Store Bills, My Bills & GSTR-1 Export
                    What it is:
                    Catalog Studio’s wholesale billing history and tax-filing export center for both suppliers (/supplier/bills) and buyers (/live-stock/bills).

                    Who uses it:
                    Wholesale suppliers, billing clerks, CAs/accountants preparing GSTR-1 returns, and retailers downloading purchase invoices.

                    Key benefits:
                    • Download clean GST tax invoice PDFs for both online Live Stock orders and offline Manual Bills.
                    • Filter by date range and export to Excel (.xlsx) or a ready-to-file GSTR-1 Excel report (gstr1.xlsx) in one click.
                    • Works with Optional Bill Lock — sealed totals unlock with the store owner’s bill key while buyers can still read their own invoice copies.

                    How to use it:
                    Supplier:
                    1) Open Supplier → Store Bills (/supplier/bills).
                    2) Filter by date range, download any GST bill PDF, export Excel (.xlsx), or click Export GSTR-1 Excel.

                    Buyer:
                    1) Open Live Stock → My bills (/live-stock/bills) to filter purchase invoices by date, download PDFs, or export Excel.

                    Note: For your Catalog Studio subscription tax invoices, open Account → Transactions (/transactions) and Account → Billing address (/billing-address).
                    """.trim()),
            Map.entry("hi", """
                    GST Bills, Store Bills, My Bills और GSTR-1 Export
                    क्या है:
                    होलसेल बिक्री व खरीदारी के सभी GST बिल PDF, Excel और GSTR-1 रिपोर्ट डाउनलोड करने की सुविधा।

                    मुख्य फायदे:
                    • ऑनलाइन Live Stock और ऑफ़लाइन Manual Bill दोनों के GST PDF एक जगह।
                    • CA और टैक्स फाइलिंग के लिए 1-क्लिक GSTR-1 Excel (gstr1.xlsx) एक्सपोर्ट।

                    कैसे इस्तेमाल करें:
                    • सप्लायर: Supplier → Store Bills (/supplier/bills) से PDF, Excel और GSTR-1 Excel डाउनलोड करें।
                    • बायर: Live Stock → My bills (/live-stock/bills) से अपनी खरीद के बिल लें।
                    """.trim())
    );

    static final Map<String, String> MARKETPLACE = Map.ofEntries(
            Map.entry("en", """
                    Marketplace Connections (Meesho, Flipkart, Amazon, Myntra)
                    What it is:
                    Marketplaces (/marketplaces) connects your seller accounts so Catalog Studio can publish listings, sync stock from Central Inventory, and import orders into OMS.

                    Who uses it:
                    Multi-channel e-commerce sellers selling on Meesho, Flipkart, Amazon (SP-API), or Myntra.

                    Key benefits:
                    • Manage listings, inventory, and orders for multiple marketplaces from one dashboard.
                    • Seller API tokens/passwords are encrypted with your own key — never exposed in plain text.
                    • Enables 1-click multi-channel publishing straight from the Product Review page.

                    How to use it:
                    1) Open OMS & Inventory → Marketplaces (/marketplaces).
                    2) Choose Meesho, Flipkart, Amazon (SP-API OAuth), or Myntra Partner and connect using your seller portal credentials.
                    3) Imported orders appear in OMS & Inventory → Order Manager (/orders), and stock updates push from Central Inventory (/inventory).

                    Never paste marketplace passwords or API secrets in support chat. For shipping-label PDF cropping, use Seller tools → Label tools (/tools/labels).
                    """.trim()),
            Map.entry("hi", """
                    Marketplace Connections (Meesho, Flipkart, Amazon, Myntra)
                    क्या है:
                    OMS & Inventory → Marketplaces (/marketplaces) से आप अपने सेलर अकाउंट जोड़ते हैं ताकि ऑर्डर OMS में सिंक हों और स्टॉक अपडेट हो।

                    मुख्य फायदे:
                    • एक ही जगह से कई मार्केटप्लेस पर लिस्टिंग, स्टॉक और ऑर्डर सिंक।
                    • आपके API सीक्रेट एन्क्रिप्टेड रहते हैं।

                    कैसे इस्तेमाल करें:
                    1) OMS & Inventory → Marketplaces (/marketplaces) खोलें।
                    2) Meesho / Flipkart / Amazon / Myntra चुनकर कनेक्ट करें।
                    3) चैट में कभी भी पासवर्ड या API सीक्रेट न भेजें।
                    """.trim())
    );

    static final Map<String, String> ANALYTICS = Map.ofEntries(
            Map.entry("en", """
                    Sales Analytics & Dashboard KPIs
                    What it is:
                    Sales analytics (/analytics/sales) tracks your own store’s revenue, order trends, Average Order Value (AOV), marketplace revenue share, and low-stock SKU alerts.

                    Who uses it:
                    Business owners, e-commerce managers, and merchandising teams monitoring daily growth and restocking decisions.

                    Key benefits:
                    • Interactive 7-day, 30-day, and 90-day revenue and order trend graphs.
                    • Side-by-side comparison across Meesho, Flipkart, Amazon, and Myntra.
                    • Instant low-stock SKU alerts help you restock bestsellers before running out.

                    How to use it:
                    1) Open OMS & Inventory → Sales analytics (/analytics/sales), or check summary KPIs on Dashboard (/dashboard).
                    2) Filter by date range (7/30/90 days) and marketplace (Meesho, Flipkart, Amazon, Myntra).
                    3) Review top-performing SKUs, AOV, and low-stock alerts.

                    Note: Sales analytics analyzes your own orders. To research public marketplace bestsellers, use Seller tools → Trending products (/trending).
                    """.trim()),
            Map.entry("hi", """
                    Sales Analytics और Dashboard KPIs
                    क्या है:
                    Sales analytics (/analytics/sales) आपके अपने ऑर्डर का रेवेन्यू, ऑर्डर ट्रेंड ग्राफ, AOV, मार्केटप्लेस शेयर और लो-स्टॉक अलर्ट दिखाता है।

                    कैसे इस्तेमाल करें:
                    1) OMS & Inventory → Sales analytics (/analytics/sales) खोलें।
                    2) 7, 30 या 90 दिन और मार्केटप्लेस फ़िल्टर चुनें।
                    3) यह आपके ऑर्डर का डेटा है; मार्केट रिसर्च के लिए Trending products (/trending) इस्तेमाल करें।
                    """.trim())
    );

    static final Map<String, String> CAMPAIGNS = Map.ofEntries(
            Map.entry("en", """
                    Promo Campaigns (WhatsApp, SMS & Email Marketing)
                    What it is:
                    Promo Campaigns (/promo-campaigns) lets sellers and suppliers send targeted promotional offers via WhatsApp, SMS, or Email to relevant buyers.

                    Who uses it:
                    Wholesale suppliers, brand owners, and sellers launching new collections, festival offers, or clearance sales.

                    Key benefits:
                    • Target precisely by state, city, or buyer shopping interests — no wasted ad spend.
                    • Live audience reach and transparent pricing preview before you pay.
                    • Quick admin quality review before dispatch; rejected campaigns are refunded automatically.
                    • Track delivery and performance under Campaign History, Payments, and Analytics.

                    How to use it:
                    1) Open Campaigns → Promo Campaigns (/promo-campaigns).
                    2) Click Create Campaign, choose WhatsApp, SMS, or Email, and write your offer message.
                    3) Select target state, city, or shopping interests and preview estimated reach & cost.
                    4) Pay securely via Cashfree. Track results under Campaigns → Campaign Analytics.
                    """.trim()),
            Map.entry("hi", """
                    Promo Campaigns (WhatsApp, SMS और ईमेल मार्केटिंग)
                    क्या है:
                    Campaigns → Promo Campaigns (/promo-campaigns) से आप राज्य, शहर या शॉपिंग इंटरेस्ट के हिसाब से WhatsApp, SMS या ईमेल ऑफर भेज सकते हैं।

                    मुख्य फायदे:
                    • भुगतान से पहले अनुमानित ऑडियंस और कीमत देखें।
                    • एडमिन रिव्यू में कैंपेन रिजेक्ट होने पर ऑटोमैटिक रिफंड।

                    कैसे इस्तेमाल करें:
                    1) Campaigns → Promo Campaigns खोलें और Create Campaign दबाएँ।
                    2) चैनल और ऑडियंस चुनें, मैसेज लिखें और Cashfree से भुगतान करें।
                    """.trim())
    );

    static final Map<String, String> STORE_COUPONS = Map.ofEntries(
            Map.entry("en", """
                    Supplier Store Coupons
                    What it is:
                    Supplier Coupons (/supplier/coupons) lets wholesale store owners create store-specific discount coupons for retailers buying on Live Stock.

                    Who uses it:
                    Wholesale store owners and Store Managers wanting to boost repeat bulk orders or clear seasonal stock.

                    Key benefits:
                    • Incentivizes higher order values and loyal B2B buyers on Live Stock.
                    • Admin review ensures clean, valid offers before going live to buyers.

                    How to use it:
                    1) Open Supplier → Supplier Coupons (/supplier/coupons).
                    2) Create a coupon code with discount details and validity.
                    3) Once approved, buyers can apply your store coupon directly while checking out on Live Stock.
                    """.trim()),
            Map.entry("hi", """
                    Supplier Store Coupons
                    क्या है:
                    Supplier → Supplier Coupons (/supplier/coupons) से होलसेल स्टोर मालिक और स्टोर मैनेजर Live Stock खरीदारों के लिए डिस्काउंट कूपन बना सकते हैं।

                    फायदे: बल्क ऑर्डर और रिपीट ग्राहक बढ़ाता है। एडमिन अप्रूवल के बाद खरीदार चेकआउट पर कूपन लगा सकते हैं।
                    """.trim())
    );

    static final Map<String, String> REFER = Map.ofEntries(
            Map.entry("en", """
                    Refer & Earn
                    What it is:
                    Refer & Earn (/referrals) rewards you with a 1-time 50% off reward coupon when a friend signs up using your referral code or link and verifies their account.

                    Who uses it:
                    Any Catalog Studio seller or supplier with fellow business owners in their network.

                    Key benefits:
                    • Earn a 1-time 50% off reward coupon when a referred friend signs up and verifies their account.
                    • Apply that reward coupon at checkout on any Catalog Studio payment (Subscriptions, Promotions, Extra Store Seats, or Wholesale Store orders).

                    How to use it:
                    1) Open Account → Refer & Earn (/referrals).
                    2) Copy your personal referral code or link and share it with other sellers.
                    3) When a friend signs up with your code and verifies their account, you unlock a 1-time 50% off reward coupon.
                    4) Apply that coupon at checkout on any Catalog Studio payment (Subscriptions, Promotions, Extra Store Seats, or Wholesale Store orders).
                    """.trim()),
            Map.entry("hi", """
                    Refer & Earn
                    कैसे इस्तेमाल करें:
                    1) Account → Refer & Earn (/referrals) खोलें।
                    2) अपना रेफरल कोड या लिंक अन्य विक्रेताओं के साथ शेयर करें।
                    3) जब आपका मित्र आपके कोड से साइन-अप कर अकाउंट वेरिफाई करता है, तो आपको 1-बार का 50% ऑफ रिवॉर्ड कूपन मिलता है।
                    4) उस कूपन को किसी भी Catalog Studio पेमेंट (Subscriptions, Promotions, Extra Store Seats या Wholesale Store ऑर्डर) के चेकआउट पर लगाएँ।
                    """.trim())
    );

    static final Map<String, String> BILLING = Map.ofEntries(
            Map.entry("en", """
                    Subscription Plans, Cashfree Checkout & Tax Invoices
                    What it is:
                    Account → Subscription (/subscription) manages your Catalog Studio plan (Basic, Plus, Starter, Pro, Business, Photo Shoot, or Supplier plans), feature access, and monthly AI/photo quotas.

                    Who uses it:
                    Workspace owners (note: Supplier Store Staff do NOT buy a personal subscription — they inherit the store owner’s supplier plan).

                    Key benefits:
                    • Flexible plans matched to seller tools, photo shoots, or wholesale supplier stores.
                    • Secure Cashfree checkout (UPI, cards, netbanking) with instant plan activation and promo/referral coupon support.
                    • Downloadable GST Tax Invoices under Account → Transactions (/transactions).
                    • Even if a plan expires, readable grace access lets you view bills/orders/inventory/khata and download GST PDFs/Excel while write actions wait for recharge.

                    How to use it:
                    1) Open Account → Subscription (/subscription) and select a plan.
                    2) Apply any promo or referral reward coupon on Checkout, enter your 10-digit Indian mobile number, and pay via Cashfree.
                    3) Save your business GSTIN under Account → Billing address (/billing-address) for GST input credit, and download invoices from Account → Transactions (/transactions).

                    Note: Support chat cannot change plans or issue refunds — create a Billing Support Ticket with your payment reference for billing help.
                    """.trim()),
            Map.entry("hi", """
                    Subscription प्लान, Cashfree भुगतान और Tax Invoice
                    प्लान से Catalog Studio के फीचर और मासिक कोटा नियंत्रित होते हैं।
                    1) Account → Subscription (/subscription) से प्लान चुनें और कूपन लगाकर Cashfree (UPI/कार्ड/नेटबैंकिंग) से भुगतान करें।
                    2) GST इनपुट क्रेडिट के लिए Account → Billing address में GSTIN सेव करें और Account → Transactions से PDF Tax Invoice डाउनलोड करें।
                    3) स्टोर स्टाफ को अलग प्लान नहीं लेना होता — वे मालिक के सप्लायर प्लान पर चलते हैं।
                    प्लान बदलाव या रिफंड के लिए पेमेंट रेफरेंस के साथ Billing सपोर्ट टिकट बनाएं।
                    """.trim()),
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

    static final Map<String, String> ACCOUNT = Map.ofEntries(
            Map.entry("en", """
                    Account, Login, Google Sign-In & Languages
                    What it is:
                    Secure authentication and workspace preferences for your Catalog Studio account.

                    Key benefits:
                    • Passwords are stored as BCrypt hashes — Catalog Studio never sees, shows, or emails your original password.
                    • Continue with Google automatically links if you already registered with the same email.
                    • 30-day persistent sessions via refresh tokens, plus 12 dashboard & support chat languages (English, Hindi, Bengali, Marathi, Tamil, Kannada, Punjabi, Gujarati, Odia, Urdu, Japanese, Chinese).

                    How to manage your account:
                    1) Forgot password? Open Login → Forgot password (/forgot-password) to reset via email.
                    2) Switch Google accounts: click Logout in the sidebar, then tap Continue with Google.
                    3) Change language anytime from the top-right language dropdown or Account → Settings (/settings).
                    4) Inspect encryption & bill lock proof under Settings → Data security (/settings/security).

                    Never paste a password, OTP, bill key, or API secret in support chat.
                    """.trim()),
            Map.entry("hi", """
                    अकाउंट, लॉगिन, Google Sign-In और भाषा
                    • पासवर्ड BCrypt हैश में सेव होता है — स्टाफ मूल पासवर्ड नहीं पढ़ सकता।
                    • भूल गए हों तो Login → Forgot password इस्तेमाल करें, या Continue with Google से लॉगिन करें।
                    • ऊपर दाईं ओर या Account → Settings से 12 भाषाओं में कभी भी बदलें।
                    • चैट में कभी पासवर्ड, OTP या बिल कुंजी न भेजें।
                    """.trim())
    );

    static final Map<String, String> TUTORIALS = Map.ofEntries(
            Map.entry("en", """
                    App Guide & E-commerce Tutorials
                    What it is:
                    Built-in step-by-step video libraries inside Catalog Studio:
                    • App Guide (/app-guide): walkthrough videos showing how to use every Catalog Studio feature (available to all signed-in users, including Hindi/Bengali dubbed series).
                    • E-commerce Tutorials (/tutorials): seller training videos covering marketplace growth, listing optimization, and operations.

                    Who uses it:
                    New sellers, store staff onboarding, and business owners learning e-commerce best practices.

                    How to use it:
                    1) Open Learn → App Guide (/app-guide) for platform walkthrough videos.
                    2) Open Learn → Tutorials (/tutorials) for e-commerce training courses (requires plan access).
                    """.trim()),
            Map.entry("hi", """
                    App Guide और E-commerce Tutorials
                    • Learn → App Guide (/app-guide): Catalog Studio के हर फीचर के वीडियो गाइड (हिंदी/बंगाली डब सहित)।
                    • Learn → Tutorials (/tutorials): ई-कॉमर्स और मार्केटप्लेस ग्रोथ ट्रेनिंग वीडियो।
                    """.trim())
    );

    static final Map<String, String> OVERVIEW = Map.ofEntries(
            Map.entry("en", """
                    Catalog Studio Help — Complete Feature Directory
                    Ask me about any feature below (even with spelling mistakes!) to get What it is, Who uses it, Key benefits, and Step-by-step instructions:

                    Seller Tools:
                    1) Trending products (/trending) — research ranked Flipkart, Amazon & Meesho bestsellers
                    2) Product Photo Shoot (/shoot) — AI studio & lifestyle catalog photos
                    3) Product analysis (/products/analyze) — AI SEO titles, descriptions & 1-click multi-channel publish
                    4) Label crop & Merge PDF (/tools/labels) — crop Flipkart, Meesho & Amazon shipping labels in browser
                    5) Meesho profit calculator (/tools/meesho-calculator) — margin, GST/ITC, Return & RTO estimator
                    6) Chrome extension (/extension) — 1-click Meesho catalog listing autofill

                    OMS & Central Inventory:
                    7) OMS / Order Manager (/orders) — sync & fulfil marketplace orders, Shiprocket/Delhivery couriers
                    8) Central Inventory (/inventory) — master stock across Meesho, Flipkart, Amazon, Myntra & Wholesale
                    9) Marketplaces (/marketplaces) & Sales analytics (/analytics/sales)

                    Wholesale Supplier Store & Live Stock:
                    10) Create Supplier Store (/supplier/store) — GSTIN-verified wholesale storefront
                    11) Store Inventory (/supplier/inventory) — add, reuse analyzed products, camera capture & edit variants
                    12) Manual Bill — offline walk-in GST PDF bills with automatic stock deduction
                    13) Store Users / Team (/supplier/team) — 3 free staff seats (Manager, Billing Clerk, Inventory Clerk)
                    14) Party Khata & Stock Book (/supplier/khata), Store Bills & GSTR-1 (/supplier/bills), Store Coupons
                    15) Live Stock (/live-stock) — B2B wholesale buying & Goods Receipt

                    Security, Marketing & Account:
                    16) Store Secret Key & Data Security (/settings/security) — Optional Bill Lock, recovery codes, key rotation & encryption
                    17) Promo Campaigns (/promo-campaigns), Refer & Earn (/referrals), Subscription (/subscription), App Guide (/app-guide)

                    Try asking: "What is manual bill?", "How to create store?", "What is store secret key?", or "How does OMS work?"
                    """.trim()),
            Map.entry("hi", """
                    Catalog Studio सहायता — सभी फीचर की सूची
                    नीचे किसी भी फीचर के बारे में पूछें (स्पेलिंग गलती होने पर भी मैं समझ जाऊँगा!):

                    1) OMS / Order Manager — मार्केटप्लेस ऑर्डर और कूरियर मैनेजमेंट
                    2) Manual Bill — ऑफ़लाइन GST PDF बिल + ऑटो स्टॉक कटौती
                    3) Store Create — GSTIN वेरिफाइड होलसेल सप्लायर स्टोर बनाना
                    4) Store Inventory और Central Inventory — स्टॉक व वेरिएंट मैनेजमेंट
                    5) Store Users / Team — 3 फ्री स्टाफ सीट (मैनेजर, बिलिंग क्लर्क, इन्वेंटरी क्लर्क)
                    6) Store Secret Key / बिल लॉक — डेटा सुरक्षा, रिकवरी कोड और कुंजी बदलना
                    7) Label Crop & Merge PDF — Flipkart / Meesho / Amazon शिपिंग लेबल क्रॉप
                    8) Trending Products — टॉप-सेलिंग प्रोडक्ट रिसर्च
                    9) Product Photo Shoot — AI कैटलॉग फोटोशूट
                    10) Chrome Extension — Meesho लिस्टिंग ऑटोफिल
                    11) Product Analysis, Meesho Profit Calculator, Live Stock, Party Khata, GSTR-1, Sales Analytics, Promo Campaigns, Subscription व Refer & Earn।
                    """.trim())
    );

    /** Compact summaries used when a user asks about 2–3 features in a single message. */
    static final Map<String, String> SHORT_SUMMARY_EN = Map.ofEntries(
            Map.entry("OMS", "• OMS / Order Manager (/orders): Central dashboard for Flipkart, Amazon, Meesho & Myntra orders, courier booking (Shiprocket/Delhivery/Manual), and stock sync. Open OMS & Inventory → Order Manager."),
            Map.entry("MANUAL_BILL", "• Manual Bill (/supplier/inventory → Manual bill): Create instant offline/walk-in GST PDF invoices that auto-deduct from Supplier Inventory and flow into Store Bills, GSTR-1, and Party Khata."),
            Map.entry("STORE_CREATE", "• Create Supplier Store (/supplier/store): Set up your GSTIN-verified wholesale B2B store with locked trade name, bank details, and policies so you can sell on Live Stock and create Manual Bills."),
            Map.entry("STORE_INVENTORY", "• Store Inventory (/supplier/inventory): Manage wholesale products, reuse already-analyzed items with zero extra AI quota, snap camera photos, edit sizes/colours/prices/stock, and publish online or keep offline."),
            Map.entry("CENTRAL_INVENTORY", "• Central Inventory (/inventory): Master warehouse stock across Meesho, Flipkart, Amazon, Myntra & Wholesale — analyze once, publish everywhere, and auto-credit stock on wholesale Goods Receipt."),
            Map.entry("STORE_TEAM", "• Store Users / Team (/supplier/team): Invite up to 3 free staff seats (Store Manager, Billing Clerk, Inventory Clerk) under the owner’s supplier plan — no separate staff subscription needed."),
            Map.entry("SECURITY", "• Store Secret Key / Data Security (/settings/security): BCrypt passwords, encrypted PAN/bank/marketplace secrets, plus Optional Bill Lock (owner secret key + recovery codes + key rotation) to seal bill & khata totals."),
            Map.entry("LABEL_CROP", "• Label Crop & Merge PDF (/tools/labels): Crop Flipkart, Meesho & Amazon shipping-label PDFs in your browser (4×6 thermal or A4 4-per-sheet, optional QR thank-you page) and merge 2–40 PDFs."),
            Map.entry("TRENDING", "• Trending Products (/trending): Research ranked Flipkart, Amazon & Meesho bestsellers by category with price/MRP, ratings, and direct Open listing links."),
            Map.entry("SHOOT", "• Product Photo Shoot (/shoot): Generate AI studio catalog photos (Meesho Indian lifestyle or Flipkart/Amazon pure white RGB 255,255,255) and hand off in 1 click to Analyze once."),
            Map.entry("EXTENSION", "• Chrome Extension (/extension): Autofill Meesho catalog listing forms (titles, GST, HSN, packer, price rules, packaging, keywords) directly from Catalog Studio using a secure pairing key."),
            Map.entry("PRODUCT_ANALYSIS", "• AI Product Analysis (/products/analyze): Upload product photos to generate SEO titles, descriptions, attributes & keywords, then publish to Central Inventory & channels in one click."),
            Map.entry("CALCULATOR", "• Meesho Profit Calculator (/tools/meesho-calculator): Estimate per-order & 30-day profit, margin %, buyer price, GST/ITC, Return (% or ₹), and RTO (% or ₹) before listing."),
            Map.entry("LIVE_STOCK", "• Live Stock (/live-stock): B2B wholesale marketplace where retailers order from GST-verified suppliers and confirm Goods Receipt to credit inventory."),
            Map.entry("KHATA", "• Party Khata & Stock Book (/supplier/khata): Digital udhaar credit book per party (balances & partial payments) plus immutable Stock Ledger."),
            Map.entry("GST_BILLS", "• GST Bills & GSTR-1 (/supplier/bills & /live-stock/bills): Download GST PDF invoices, filter by date, and export Excel (.xlsx) or GSTR-1 Excel reports."),
            Map.entry("MARKETPLACE", "• Marketplaces (/marketplaces): Connect Meesho, Flipkart, Amazon SP-API & Myntra with encrypted credentials for listing, stock & order sync."),
            Map.entry("ANALYTICS", "• Sales Analytics (/analytics/sales): Track 7/30/90-day revenue graphs, order counts, AOV, marketplace share, and low-stock SKU alerts."),
            Map.entry("CAMPAIGNS", "• Promo Campaigns (/promo-campaigns): Run targeted WhatsApp, SMS & Email campaigns by state, city, or shopping interests via Cashfree."),
            Map.entry("STORE_COUPONS", "• Supplier Coupons (/supplier/coupons): Create store discount coupons for Live Stock wholesale buyers (subject to admin approval)."),
            Map.entry("REFER", "• Refer & Earn (/referrals): Share your referral code/link and earn reward coupons when friends activate a paid plan."),
            Map.entry("BILLING", "• Subscription & Billing (/subscription): Manage plans, quotas, Cashfree checkout, coupons, and downloadable GST tax invoices (/transactions)."),
            Map.entry("ACCOUNT", "• Account & Login (/settings): BCrypt password security, Forgot password reset, Google Sign-In, and 12 supported languages."),
            Map.entry("TUTORIALS", "• App Guide & Tutorials (/app-guide & /tutorials): Step-by-step platform walkthrough videos and e-commerce training.")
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
            Map.entry("or", "\n\nଏଥିରୁ ଉତ୍ତର ନ ମିଳିଲେ ସପୋರ್ଟ ଟିକେଟ୍ ତିଆରି କରନ୍ତୁ।"),
            Map.entry("ja", "\n\nこれで解決しない場合はサポートチケットを作成してください。"),
            Map.entry("zh", "\n\n如仍未解答，请创建支持工单。")
    );
}
