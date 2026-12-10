-- ============================================================================
--  Ndagani Agrovet POS  -  seed data
--  Run AFTER schema.sql:    mysql -u root -p ndagani_pos < db/seed.sql
--
--  Demo logins (password hashes are SHA-256; see PasswordUtil):
--      username      password         role
--      cashier1      cashier123       CASHIER
--      supervisor1   supervisor123    SUPERVISOR
--      admin         admin123         ADMIN
-- ============================================================================
USE ndagani_pos;

-- foreign-key / unique checks off so the file can be re-run cleanly.

-- Clear existing records in foreign-key-safe order
DELETE FROM sync_log;
DELETE FROM sale_items;
DELETE FROM sales;
DELETE FROM stock;
DELETE FROM products;
DELETE FROM categories;
DELETE FROM users;

-- Reset AUTO_INCREMENT counters
ALTER TABLE sync_log AUTO_INCREMENT = 1;
ALTER TABLE sale_items AUTO_INCREMENT = 1;
ALTER TABLE sales AUTO_INCREMENT = 1;
ALTER TABLE stock AUTO_INCREMENT = 1;
ALTER TABLE products AUTO_INCREMENT = 1;
ALTER TABLE categories AUTO_INCREMENT = 1;
ALTER TABLE users AUTO_INCREMENT = 1;


-- ----------------------------------------------------------------------------
--  users  (3 demo accounts, one per role)
-- ----------------------------------------------------------------------------
INSERT INTO users (id, username, password_hash, role, full_name, active) VALUES
    (1, 'cashier1',    'b4c94003c562bb0d89535eca77f07284fe560fd48a7cc1ed99f0a56263d616ba',
        'CASHIER',    'John Mwangi',    1),
    (2, 'supervisor1', '02423ab2e61297b8262449c93e19be42fb5bbb275860a7d93b1ebdc7b6535ed7',
        'SUPERVISOR', 'Mary Njoki',     1),
    (3, 'admin',       '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9',
        'ADMIN',      'Peter Ndagani',  1);

-- ----------------------------------------------------------------------------
--  categories  (the four product lines from the case study)
-- ----------------------------------------------------------------------------
INSERT INTO categories (id, name, description) VALUES
    (1, 'Seeds',           'Maize, bean and vegetable seed.'),
    (2, 'Fertilizer',      'DAP, CAN, NPK and other soil nutrients.'),
    (3, 'Animal Feeds',    'Dairy meal, layers mash and chick mash.'),
    (4, 'Veterinary Drugs','Injectables, sprays and dewormers for livestock.');

-- ----------------------------------------------------------------------------
--  products  (12 realistic agrovet lines, prices in KSh)
-- ----------------------------------------------------------------------------
INSERT INTO products (id, category_id, name, sku, unit_price, unit) VALUES
    -- Seeds
    (1, 1, 'Maize Seed H614 (2kg)',       'SED-MAZ-2',  450.00,  'packet'),
    (2, 1, 'Bean Seed KAT B1 (2kg)',      'SED-BN-2',   380.00,  'packet'),
    (3, 1, 'Sukuma Wiki Seed (50g)',      'SED-SUK-50', 120.00,  'packet'),
    -- Fertilizer
    (4, 2, 'DAP Fertilizer (50kg)',       'FERT-DAP-50',3500.00, 'bag'),
    (5, 2, 'CAN Fertilizer (50kg)',       'FERT-CAN-50',2800.00, 'bag'),
    (6, 2, 'NPK 17-17-17 (50kg)',         'FERT-NPK-50',3200.00, 'bag'),
    -- Animal Feeds
    (7, 3, 'Dairy Meal (50kg)',           'FEED-DRY-50', 2400.00, 'bag'),
    (8, 3, 'Layers Mash (50kg)',          'FEED-LAY-50', 2300.00, 'bag'),
    (9, 3, 'Chick Mash (25kg)',           'FEED-CHK-25', 1500.00, 'bag'),
    -- Veterinary Drugs
    (10, 4, 'Penicillin Injectable (100ml)','VET-PEN-100', 650.00, 'vial'),
    (11, 4, 'Oxytetracycline Spray (250ml)','VET-OXY-250',  480.00, 'bottle'),
    (12, 4, 'Albendazole Dewormer (500ml)','VET-ALB-500',  900.00, 'bottle');

-- ----------------------------------------------------------------------------
--  stock  (one row per product)
--  DAP starts at 4 bags - the true physical count from the case-study
--  discrepancy. The new system keeps this figure honest because every sale
--  decrements it inside one database transaction (SaleDao.checkout).
-- ----------------------------------------------------------------------------
INSERT INTO stock (product_id, quantity_on_hand, reorder_level, last_counted_at) VALUES
    (1,  20, 5,  NOW()),    -- Maize Seed H614
    (2,  15, 5,  NOW()),    -- Bean Seed KAT B1
    (3,  30, 10, NOW()),    -- Sukuma Wiki
    (4,   4, 5,  NOW()),    -- DAP Fertilizer  (case-study: 4 bags on the shelf)
    (5,  12, 5,  NOW()),    -- CAN
    (6,  10, 5,  NOW()),    -- NPK
    (7,  18, 5,  NOW()),    -- Dairy Meal
    (8,  22, 5,  NOW()),    -- Layers Mash
    (9,  25, 10, NOW()),    -- Chick Mash
    (10, 40, 10, NOW()),    -- Penicillin
    (11, 35, 10, NOW()),    -- Oxytetracycline
    (12, 28, 10, NOW());    -- Albendazole

-- ----------------------------------------------------------------------------
--  Two sample sales so the back-office Reports panel is non-empty on first
--  run. Both are dated today; receipt numbers are unique.
-- ----------------------------------------------------------------------------
INSERT INTO sales (id, sale_date, cashier_id, payment_type, total_amount, amount_paid, receipt_no, mpesa_reference) VALUES
    (1, NOW(),                     1, 'CASH',  3850.00, 4000.00, 'RCP-100001', NULL),
    (2, NOW() - INTERVAL 1 HOUR,   2, 'MPESA',  650.00,  650.00, 'RCP-100002', 'QGH7KX9L21');

INSERT INTO sale_items (sale_id, product_id, product_name, quantity, unit_price, line_total) VALUES
    -- Sale 1: 1 DAP + 1 Maize seed  (3500 + 350 = 3850)
    (1, 4, 'DAP Fertilizer (50kg)',  1, 3500.00, 3500.00),
    (1, 1, 'Maize Seed H614 (2kg)',  1,  450.00,  450.00),
    -- Sale 2: 1 Penicillin
    (2, 10,'Penicillin Injectable (100ml)', 1, 650.00, 650.00);

-- Re-sync the stock figures to match the two sample sales above, so the
-- on-screen stock is consistent with what the receipts say.
UPDATE stock SET quantity_on_hand = quantity_on_hand - 1 WHERE product_id = 4;  -- DAP 4 -> 3
UPDATE stock SET quantity_on_hand = quantity_on_hand - 1 WHERE product_id = 1;  -- Maize 20 -> 19
-- Note: Penicillin was sold, so reflect it too (40 -> 39).
UPDATE stock SET quantity_on_hand = quantity_on_hand - 1 WHERE product_id = 10;

-- ----------------------------------------------------------------------------
--  sync_log  (one bootstrap row)
-- ----------------------------------------------------------------------------
INSERT INTO sync_log (synced_at, client, direction, summary, status) VALUES
    (NOW(), 'SYSTEM', 'PULL', 'Database initialised with seed data.', 'SUCCESS');

-- Reset AUTO_INCREMENT counters so new inserts continue cleanly.
ALTER TABLE users      AUTO_INCREMENT = 4;
ALTER TABLE categories AUTO_INCREMENT = 5;
ALTER TABLE products   AUTO_INCREMENT = 13;
ALTER TABLE sales      AUTO_INCREMENT = 3;
ALTER TABLE sale_items AUTO_INCREMENT = 4;
ALTER TABLE sync_log   AUTO_INCREMENT = 2;
