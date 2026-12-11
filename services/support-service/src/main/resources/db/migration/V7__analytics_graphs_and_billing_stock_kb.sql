-- Detailed Knowledge Base articles for Sales Analytics graphs, Live/Offline Stock & Manual Billing,
-- Bill History / GSTR-1 export, and Khata & Stock Ledger.

INSERT INTO support_knowledge_articles (slug, locale, title, summary, body, tags, active, verified)
VALUES
(
    'analytics-graphs-and-charts',
    'en',
    'Sales Analytics Graphs, Charts, and Performance Tracking',
    'How to read revenue graphs, order trend charts, marketplace comparison charts, and SKU analytics in Catalog Studio.',
    'Sales Analytics & Graphs in Catalog Studio:
1. Open OMS & Inventory -> Sales analytics from the left sidebar (also summarized on Dashboard).
2. Switch date ranges (7 days, 30 days, 90 days) to inspect interactive revenue and order trend graphs.
3. View marketplace comparison charts showing revenue and order share across Meesho, Flipkart, Amazon, and Myntra.
4. Track KPI cards: total revenue, total orders, Average Order Value (AOV), and low-stock SKU alerts.
5. Identify top-selling products and SKUs so you know which items to restock or promote.',
    'analytics,graph,graphs,chart,charts,sales graph,revenue graph,trend,kpi,aov,marketplace chart,dashboard graph,reports',
    TRUE,
    TRUE
),
(
    'live-offline-stock-and-manual-billing',
    'en',
    'Live & Offline Stock Operation and Manual Billing System',
    'How suppliers operate one unified stock for both Live Stock online orders and offline walk-in Manual Bills with automatic stock deduction and PDF invoices.',
    'Operating Live & Offline Stock + Manual Billing in Catalog Studio:
- Unified Stock: Your Supplier Inventory (color/size stock matrix) powers both online Live Stock orders and offline walk-in sales from one place.
- Offline Manual Bill:
  1. Open Live Stock -> Supplier Inventory and click Manual bill.
  2. Select products/variants from your store stock, enter quantities, and set the GST % for the bill.
  3. Optionally enter the buyer email to email the invoice automatically (if left blank, the PDF is saved for offline download/sharing on WhatsApp or print).
  4. Click "Create bill, deduct stock & save PDF" — Catalog Studio immediately generates the PDF tax invoice and deducts the sold quantities from your live stock.
- Online Live Stock Order Flow:
  1. Buyer selects variants/quantities and clicks "Apply / preview bill", then places the order (stock is automatically reserved).
  2. Supplier opens Live Stock -> Supplier Orders to accept the order, edit the tax invoice ("Edit bill") if needed, or reject (which releases reserved stock).
  3. Buyer pays to the supplier bank account shown on the invoice (UPI / NEFT / cash) and uploads the payment receipt.
  4. Supplier dispatches or marks fulfilled; buyer confirms Goods Receipt to automatically credit received stock into their own Catalog Studio Inventory.',
    'manual bill,offline bill,offline stock,live stock,billing system,bill flow,deduct stock,pdf bill,tax invoice,gst bill,walk-in bill,goods receipt,reserve stock,supplier inventory',
    TRUE,
    TRUE
),
(
    'bill-history-gstr1-and-khata-ledger',
    'en',
    'Store Bills, My Bills, GSTR-1 Excel Export, and Khata / Stock Ledger',
    'How to view bill history, download PDFs, export Excel & GSTR-1 reports, and track customer Khata (udhaar) and stock movements.',
    'Bill History, GSTR-1 Export, and Khata / Stock Ledger:
- Store Bills (Suppliers): Open Live Stock -> Store bills to filter accepted and fulfilled invoices by date range, download any bill PDF, export bills to Excel (.xlsx), or export a ready-to-file GSTR-1 Excel report (gstr1.xlsx).
- My Bills (Buyers): Open Live Stock -> My bills to filter your purchase invoices by date, download PDFs, or export to Excel.
- Khata & Stock Ledger (Suppliers): Open Live Stock -> Khata & Stock Ledger to:
  1. Track customer credit (udhaar), balances, and partial payments per party under the Khata tab.
  2. Audit every online order reservation, manual offline bill deduction, restock, and adjustment in the immutable Stock Ledger tab.',
    'store bills,my bills,bill history,gstr1,gstr-1,excel export,khata,udhaar,ledger,stock ledger,credit,partial payment,stock movement,accounting',
    TRUE,
    TRUE
)
ON CONFLICT (slug) DO UPDATE
SET
    title = EXCLUDED.title,
    summary = EXCLUDED.summary,
    body = EXCLUDED.body,
    tags = EXCLUDED.tags,
    active = TRUE,
    verified = TRUE;
