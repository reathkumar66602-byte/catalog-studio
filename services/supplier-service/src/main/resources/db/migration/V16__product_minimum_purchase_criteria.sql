-- Add minimum purchase criteria (MOQ pieces and optional minimum purchase amount) to wholesale products.
-- Existing products default to min_order_qty = 1 and min_order_amount = NULL (no restriction).

ALTER TABLE wholesale_products
    ADD COLUMN IF NOT EXISTS min_order_qty    INT            NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS min_order_amount NUMERIC(12, 2);

ALTER TABLE wholesale_products
    DROP CONSTRAINT IF EXISTS chk_wholesale_products_min_order_qty;
ALTER TABLE wholesale_products
    ADD CONSTRAINT chk_wholesale_products_min_order_qty
        CHECK (min_order_qty BETWEEN 1 AND 100000);

ALTER TABLE wholesale_products
    DROP CONSTRAINT IF EXISTS chk_wholesale_products_min_order_amount;
ALTER TABLE wholesale_products
    ADD CONSTRAINT chk_wholesale_products_min_order_amount
        CHECK (min_order_amount IS NULL OR min_order_amount >= 0);
