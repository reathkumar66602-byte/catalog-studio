-- Add verified Support KB article explaining Store Inventory Minimum Purchase Criteria (MOQ & Min Order Amount).
INSERT INTO support_knowledge_articles (slug, locale, title, summary, body, tags, active, verified)
VALUES (
    'store-minimum-purchase-criteria',
    'en',
    'Minimum Purchase Criteria (MOQ & Min Order Amount) for Store Inventory',
    'How wholesale store owners and inventory staff set minimum order quantity (MOQ) and minimum purchase amount on products, and how buyers meet them on Live Stock.',
    'How Minimum Purchase Criteria work in Catalog Studio Wholesale Store:

1. Setting Minimum Purchase when adding or editing inventory:
   - Open Wholesale Store -> Store Inventory (/supplier/inventory).
   - Click Add product (or Edit on an existing product).
   - Under "Minimum purchase criteria (online wholesale)":
     • Minimum order quantity (MOQ, pcs): Default is 1 pc (no restriction). Set any number from 1 to 100,000 (for example 4, 6, 12, or 24 pcs for wholesale lots/sets).
     • Minimum order amount (₹, optional): Leave blank for no amount minimum, or set a minimum subtotal (for example ₹2,000) required on that product.
   - Save or Publish to Live Stock. You can update or clear these rules anytime via Edit product.

2. How online Live Stock bookings validate minimum purchase:
   - Live Stock cards and product pages display the MOQ / minimum purchase badge clearly so buyers know the requirement upfront.
   - Buyers can mix any colours and sizes of the same product to reach the minimum quantity (pcs) and/or minimum amount (₹).
   - The booking summary shows live progress (how many more pieces or rupees are needed) and enables Place Order once criteria are met.
   - Both order preview (/wholesale/buyer/orders/preview) and order placement (/wholesale/buyer/orders) strictly enforce these rules on the server.

3. Offline Manual Bills stay unrestricted:
   - Shop counter Manual Bills (walk-in or sample billing from Store Inventory) are NOT blocked by online wholesale minimum purchase criteria so store staff can bill any quantity offline.',
    'minimum purchase,moq,minimum order quantity,minimum order amount,min qty,min amount,store inventory,wholesale,live stock,supplier,add product,edit product,lot,set',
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
