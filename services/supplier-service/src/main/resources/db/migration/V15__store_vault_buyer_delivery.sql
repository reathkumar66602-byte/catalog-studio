-- Buyer invoices stay available when the store vault is locked.
-- Store books remain owner-sealed. Buyer copies are wrapped with the platform data key
-- so checkout, My bills, and invoice PDFs keep working without the store bill key.

ALTER TABLE wholesale_orders
    ADD COLUMN IF NOT EXISTS buyer_amounts_enc TEXT;

ALTER TABLE wholesale_order_items
    ADD COLUMN IF NOT EXISTS buyer_item_amounts_enc TEXT;

ALTER TABLE wholesale_party_pending_posts
    ADD COLUMN IF NOT EXISTS amount_enc TEXT;

ALTER TABLE wholesale_party_pending_posts
    ALTER COLUMN amount DROP NOT NULL;
