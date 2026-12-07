-- Improve Live Stock retrieval so chat does not miss wholesale help.
UPDATE support_knowledge_articles
SET
    tags = 'wholesale,supplier,retailer,gst,live,stock,livestock,live-stock,bills,orders',
    summary = 'Live Stock wholesale: buyer orders, supplier store, GST, bills, goods receipt.'
WHERE slug = 'wholesale-supplier-retailer' AND locale = 'en';
