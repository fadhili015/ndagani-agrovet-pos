-- ============================================================================
--  Ndagani Agrovet POS  -  database schema
--  Database: ndagani_pos   Engine: InnoDB (transactional, FK-safe)
--  MySQL 8
--
--  Run once, as a privileged user, BEFORE seed.sql:
--       mysql -u root -p < db/schema.sql
--  then:
--       mysql -u root -p ndagani_pos < db/seed.sql
--
--  Tables (the four core entities required by Task One are users, products,
--  stock and sales; categories, sale_items and sync_log support them and the
--  later tasks):
--      users        system users (cashier / supervisor / admin)
--      categories   product categories (Seeds, Fertilizer, Animal Feeds, Vet Drugs)
--      products     the catalogue
--      stock        physical stock balance, one row per product
--      sales        a completed sale / one receipt
--      sale_items   one line of a sale
--      sync_log     audit trail of every RMI synchronisation
-- ============================================================================

DROP DATABASE IF EXISTS ndagani_pos;
CREATE DATABASE ndagani_pos
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;
USE ndagani_pos;

-- ----------------------------------------------------------------------------
--  users  -  login accounts and their role.
--  password_hash holds the SHA-256 hex digest of the plain-text password
--  (see com.ndagani.pos.util.PasswordUtil). The plain password is never stored.
-- ----------------------------------------------------------------------------
CREATE TABLE users (
    id            INT          NOT NULL AUTO_INCREMENT,
    username      VARCHAR(50)  NOT NULL,
    password_hash CHAR(64)     NOT NULL,                 -- SHA-256 hex = 64 chars
    role          VARCHAR(20)  NOT NULL,                 -- CASHIER | SUPERVISOR | ADMIN
    full_name     VARCHAR(100) NOT NULL,
    active        TINYINT(1)   NOT NULL DEFAULT 1,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_users_username (username)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
--  categories  -  product groupings shown in the JavaFX category list.
-- ----------------------------------------------------------------------------
CREATE TABLE categories (
    id          INT          NOT NULL AUTO_INCREMENT,
    name        VARCHAR(60)  NOT NULL,
    description VARCHAR(255) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_categories_name (name)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
--  products  -  the catalogue. unit_price is DECIMAL(10,2) so money rounds
--  predictably (matches java.math.BigDecimal in the model).
-- ----------------------------------------------------------------------------
CREATE TABLE products (
    id          INT             NOT NULL AUTO_INCREMENT,
    category_id INT             NOT NULL,
    name        VARCHAR(100)    NOT NULL,
    sku         VARCHAR(40)     NOT NULL,                 -- stock-keeping unit
    unit_price  DECIMAL(10,2)   NOT NULL,
    unit        VARCHAR(20)     NOT NULL DEFAULT 'each',  -- bag / packet / vial / ...
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_products_sku (sku),
    KEY idx_products_category (category_id),
    CONSTRAINT fk_products_category
        FOREIGN KEY (category_id) REFERENCES categories(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
--  stock  -  the physical stock balance for one product.
--  product_id is BOTH the primary key and the foreign key, so there is exactly
--  one stock row per product. quantity_on_hand is decremented INSIDE the sale
--  transaction (SaleDao.checkout) so the book figure and the shelf figure can
--  never drift - the "12 in the book, 4 on the shelf" problem in the case
--  study is therefore impossible once this system is in use.
--  last_counted_at   - the Saturday manual count the shop still performs.
--  last_updated_at   - every automatic movement (sale or back-office edit).
-- ----------------------------------------------------------------------------
CREATE TABLE stock (
    product_id        INT          NOT NULL,
    quantity_on_hand  INT          NOT NULL DEFAULT 0,
    reorder_level     INT          NOT NULL DEFAULT 5,
    last_updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_counted_at   DATETIME     NULL,
    PRIMARY KEY (product_id),
    CONSTRAINT fk_stock_product
        FOREIGN KEY (product_id) REFERENCES products(id)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
--  sales  -  one completed sale = one receipt.
--  receipt_no is shown to the customer and printed on the till slip.
--  mpesa_reference carries the Safaricom transaction code when payment_type
--  is MPESA; it is NULL for cash sales.
--  amount_paid is what the customer tendered (cash) or the M-Pesa amount;
--  total_amount is what the goods cost.
-- ----------------------------------------------------------------------------
CREATE TABLE sales (
    id              INT             NOT NULL AUTO_INCREMENT,
    sale_date       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cashier_id      INT             NOT NULL,
    payment_type    VARCHAR(20)     NOT NULL,             -- CASH | MPESA
    total_amount    DECIMAL(10,2)   NOT NULL,
    amount_paid     DECIMAL(10,2)   NOT NULL,
    receipt_no      VARCHAR(30)     NOT NULL,
    mpesa_reference VARCHAR(30)     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_sales_receipt (receipt_no),
    KEY idx_sales_date (sale_date),
    KEY idx_sales_cashier (cashier_id),
    KEY idx_sales_payment (payment_type),
    CONSTRAINT fk_sales_cashier
        FOREIGN KEY (cashier_id) REFERENCES users(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
--  sale_items  -  one line of a sale.
--  unit_price is COPIED onto the line at sale time, so a later price change
--  (e.g. via the RMI head-office service) does not alter historic receipts.
--  product_name is copied for the same reason and for readable old receipts.
-- ----------------------------------------------------------------------------
CREATE TABLE sale_items (
    id           INT             NOT NULL AUTO_INCREMENT,
    sale_id      INT             NOT NULL,
    product_id   INT             NOT NULL,
    product_name VARCHAR(100)    NOT NULL,
    quantity     INT             NOT NULL,
    unit_price   DECIMAL(10,2)   NOT NULL,
    line_total   DECIMAL(10,2)   NOT NULL,
    PRIMARY KEY (id),
    KEY idx_items_sale (sale_id),
    KEY idx_items_product (product_id),
    CONSTRAINT fk_items_sale
        FOREIGN KEY (sale_id) REFERENCES sales(id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_items_product
        FOREIGN KEY (product_id) REFERENCES products(id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
--  sync_log  -  audit trail of every RMI synchronisation.
--  direction is PULL (client fetched from head office) or PUSH (client sent up).
--  The Swing back-office "Synchronization" panel lists these rows.
-- ----------------------------------------------------------------------------
CREATE TABLE sync_log (
    id         INT          NOT NULL AUTO_INCREMENT,
    synced_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    client     VARCHAR(60)  NOT NULL,          -- e.g. "JAVAFX-POS" / "SWING-BACKOFFICE"
    direction  VARCHAR(10)  NOT NULL,          -- PULL | PUSH
    summary    VARCHAR(255) NOT NULL,
    status     VARCHAR(20)  NOT NULL,          -- SUCCESS | FAILED
    PRIMARY KEY (id),
    KEY idx_sync_time (synced_at)
) ENGINE=InnoDB;
