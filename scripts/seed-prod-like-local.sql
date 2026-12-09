-- Prod-like local demo data for Catalog Studio (idempotent).
-- Target: seller@catalogstudio.local (user_id = 2 when seeded by DevDataSeeder).
-- Safe to re-run: uses fixed external_order_id / SKU prefixes.

DO $$
DECLARE
  v_user_id BIGINT;
  v_biz_id BIGINT;
  v_meesho_conn BIGINT;
  v_amazon_conn BIGINT;
  v_flipkart_conn BIGINT;
  v_product_id BIGINT;
  v_variant_id BIGINT;
  i INT;
  day_offset INT;
  channel TEXT;
  conn_id BIGINT;
  statuses TEXT[] := ARRAY['PENDING','PROCESSING','SHIPPED','DELIVERED','CANCELLED','RETURNED'];
  cities TEXT[] := ARRAY['Mumbai','Delhi','Bengaluru','Hyderabad','Jaipur','Surat','Kolkata','Pune'];
  skus TEXT[] := ARRAY['CS-KURTI-TEAL-M','CS-KURTI-TEAL-L','CS-TOP-TEAL-S','CS-DRESS-NAVY-M','CS-SAREE-RED-F'];
BEGIN
  SELECT id INTO v_user_id FROM users WHERE lower(email) = 'seller@catalogstudio.local' LIMIT 1;
  IF v_user_id IS NULL THEN
    RAISE NOTICE 'Demo seller not found — run app once so DevDataSeeder creates seller@catalogstudio.local';
    RETURN;
  END IF;

  SELECT id INTO v_biz_id FROM businesses WHERE user_id = v_user_id LIMIT 1;

  -- Ensure marketplace connections exist (CONNECTED)
  INSERT INTO marketplace_connections (uuid, user_id, marketplace, connection_type, status, configuration_json, created_at, updated_at)
  SELECT gen_random_uuid(), v_user_id, m.marketplace, 'EXTENSION', 'CONNECTED', '{}'::jsonb, NOW(), NOW()
  FROM (VALUES ('MEESHO'), ('AMAZON'), ('FLIPKART')) AS m(marketplace)
  WHERE NOT EXISTS (
    SELECT 1 FROM marketplace_connections mc
    WHERE mc.user_id = v_user_id AND upper(mc.marketplace) = m.marketplace
  );

  UPDATE marketplace_connections
  SET status = 'CONNECTED', updated_at = NOW()
  WHERE user_id = v_user_id AND upper(marketplace) IN ('MEESHO','AMAZON','FLIPKART');

  SELECT id INTO v_meesho_conn FROM marketplace_connections WHERE user_id = v_user_id AND upper(marketplace)='MEESHO' LIMIT 1;
  SELECT id INTO v_amazon_conn FROM marketplace_connections WHERE user_id = v_user_id AND upper(marketplace)='AMAZON' LIMIT 1;
  SELECT id INTO v_flipkart_conn FROM marketplace_connections WHERE user_id = v_user_id AND upper(marketplace)='FLIPKART' LIMIT 1;

  -- Diversify a few ACTIVE catalog products to look production-like
  UPDATE products SET
    name = CASE (id % 5)
      WHEN 0 THEN 'Teal Floral Embroidered Kurti'
      WHEN 1 THEN 'Navy A-Line Cotton Dress'
      WHEN 2 THEN 'Red Banarasi Silk Saree'
      WHEN 3 THEN 'Black Slim Fit Men Shirt'
      ELSE 'Ivory Georgette Anarkali'
    END,
    product_type = CASE (id % 5)
      WHEN 0 THEN 'kurti'
      WHEN 1 THEN 'dress'
      WHEN 2 THEN 'saree'
      WHEN 3 THEN 'shirt'
      ELSE 'anarkali'
    END,
    category = 'Apparel',
    primary_color = CASE (id % 5)
      WHEN 0 THEN 'teal'
      WHEN 1 THEN 'navy'
      WHEN 2 THEN 'red'
      WHEN 3 THEN 'black'
      ELSE 'ivory'
    END,
    gender = CASE WHEN (id % 5) = 3 THEN 'Men' ELSE 'Women' END,
    status = 'ACTIVE',
    base_price = (399 + (id % 7) * 50)::numeric,
    mrp = (699 + (id % 7) * 80)::numeric,
    sku = COALESCE(NULLIF(sku, ''), 'CS-P-' || id::text),
    updated_at = NOW()
  WHERE user_id = v_user_id
    AND id IN (
      SELECT id FROM products WHERE user_id = v_user_id ORDER BY id LIMIT 8
    );

  -- Create variants + stock for ACTIVE products missing variants
  FOR v_product_id IN
    SELECT p.id FROM products p
    WHERE p.user_id = v_user_id AND p.status = 'ACTIVE'
    ORDER BY p.id
    LIMIT 8
  LOOP
    IF NOT EXISTS (SELECT 1 FROM product_variants pv WHERE pv.product_id = v_product_id) THEN
      INSERT INTO product_variants (uuid, product_id, sku, size_label, color_label, price, status, created_at, updated_at)
      VALUES
        (gen_random_uuid(), v_product_id, 'CS-' || v_product_id || '-M', 'M',
         (SELECT primary_color FROM products WHERE id = v_product_id),
         (SELECT base_price FROM products WHERE id = v_product_id), 'ACTIVE', NOW(), NOW()),
        (gen_random_uuid(), v_product_id, 'CS-' || v_product_id || '-L', 'L',
         (SELECT primary_color FROM products WHERE id = v_product_id),
         (SELECT base_price FROM products WHERE id = v_product_id), 'ACTIVE', NOW(), NOW())
      ON CONFLICT DO NOTHING;

      INSERT INTO inventory_levels (variant_id, location_code, on_hand, reserved, updated_at)
      SELECT pv.id, 'DEFAULT', 40 + (pv.id % 30), (pv.id % 3), NOW()
      FROM product_variants pv
      WHERE pv.product_id = v_product_id
        AND NOT EXISTS (SELECT 1 FROM inventory_levels il WHERE il.variant_id = pv.id);
    END IF;
  END LOOP;

  -- Seed 45 days of channel orders for sales analytics (skip if already seeded)
  IF NOT EXISTS (
    SELECT 1 FROM marketplace_channel_orders
    WHERE user_id = v_user_id AND external_order_id LIKE 'DEMO-SEED-%'
  ) THEN
    FOR i IN 1..90 LOOP
      day_offset := (i % 45);
      channel := CASE (i % 3) WHEN 0 THEN 'MEESHO' WHEN 1 THEN 'AMAZON' ELSE 'FLIPKART' END;
      conn_id := CASE channel WHEN 'MEESHO' THEN v_meesho_conn WHEN 'AMAZON' THEN v_amazon_conn ELSE v_flipkart_conn END;

      INSERT INTO marketplace_channel_orders (
        uuid, connection_id, user_id, marketplace, external_order_id, external_sub_order_id,
        status, channel_status, sku, quantity, buyer_name, shipping_city, awb, label_status,
        raw_json, ordered_at, last_synced_at, created_at, updated_at,
        price, currency, inventory_reserved, oms_status
      ) VALUES (
        gen_random_uuid(),
        conn_id,
        v_user_id,
        channel,
        'DEMO-SEED-' || lpad(i::text, 4, '0'),
        'SUB-' || i::text,
        statuses[1 + (i % array_length(statuses, 1))],
        statuses[1 + (i % array_length(statuses, 1))],
        skus[1 + (i % array_length(skus, 1))],
        1 + (i % 3),
        'Buyer ' || i,
        cities[1 + (i % array_length(cities, 1))],
        CASE WHEN i % 4 = 0 THEN NULL ELSE 'AWB' || (100000 + i)::text END,
        CASE WHEN i % 4 = 0 THEN 'NONE' ELSE 'READY' END,
        jsonb_build_object('seed', true, 'channel', channel),
        NOW() - (day_offset || ' days')::interval - ((i % 12) || ' hours')::interval,
        NOW(),
        NOW(),
        NOW(),
        (299 + (i % 11) * 45)::numeric,
        'INR',
        false,
        statuses[1 + (i % array_length(statuses, 1))]
      );
    END LOOP;
  END IF;

  RAISE NOTICE 'Prod-like seed complete for user_id=% (connections + variants/stock + demo orders)', v_user_id;
END $$;

-- Quick verification
SELECT 'products_active' AS metric, count(*)::text AS value
FROM products p JOIN users u ON u.id = p.user_id
WHERE u.email = 'seller@catalogstudio.local' AND p.status = 'ACTIVE'
UNION ALL
SELECT 'variants', count(*)::text
FROM product_variants pv
JOIN products p ON p.id = pv.product_id
JOIN users u ON u.id = p.user_id
WHERE u.email = 'seller@catalogstudio.local'
UNION ALL
SELECT 'inventory_rows', count(*)::text
FROM inventory_levels il
JOIN product_variants pv ON pv.id = il.variant_id
JOIN products p ON p.id = pv.product_id
JOIN users u ON u.id = p.user_id
WHERE u.email = 'seller@catalogstudio.local'
UNION ALL
SELECT 'demo_orders', count(*)::text
FROM marketplace_channel_orders
WHERE external_order_id LIKE 'DEMO-SEED-%';
