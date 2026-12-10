package com.ndagani.pos.dao;

import com.ndagani.pos.model.CartItem;
import com.ndagani.pos.model.PaymentType;
import com.ndagani.pos.model.Sale;
import com.ndagani.pos.util.BusinessTime;
import com.ndagani.pos.util.DatabaseConnection;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Smoke test for {@link SaleDao#checkout} using an in-memory H2 database in
 * MySQL compatibility mode.
 *
 * <p>This exercises the Task-Four transactional guarantees without needing a
 * running MySQL server:</p>
 * <ul>
 *   <li>a valid sale decrements stock and produces a receipt + line item;</li>
 *   <li>a sale exceeding available stock throws, rolls back atomically, leaves
 *       stock and the sales count untouched, and produces no receipt;</li>
 *   <li>cash under-tender and an M-Pesa mismatched amount are rejected before
 *       any database access.</li>
 * </ul>
 *
 * <p>The H2 URL is installed as the {@code db.url} system property before any
 * DAO call, so {@link DatabaseConnection} opens connections to H2 instead of
 * MySQL. The DDL is H2-friendly but mirrors the production {@code schema.sql}
 * column names and types that the DAOs touch.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
class SaleDaoCheckoutTest {

    private static final String H2_URL =
        "jdbc:h2:mem:ndagani_pos;MODE=MySQL;DB_CLOSE_DELAY=-1";

    private final SaleDao saleDao = new SaleDao();

    @BeforeAll
    static void installH2() throws SQLException {
        // Steer DatabaseConnection at the in-memory H2 database.
        System.setProperty("db.url", H2_URL);
        System.setProperty("db.user", "sa");
        System.setProperty("db.password", "");

        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS users ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(50), "
                + "password_hash CHAR(64), role VARCHAR(20), full_name VARCHAR(100), active INT)");
            st.execute("CREATE TABLE IF NOT EXISTS products ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, category_id INT, name VARCHAR(100), "
                + "sku VARCHAR(40), unit_price DECIMAL(10,2), unit VARCHAR(20))");
            st.execute("CREATE TABLE IF NOT EXISTS stock ("
                + "product_id INT PRIMARY KEY, quantity_on_hand INT, reorder_level INT, "
                + "last_updated_at DATETIME, last_counted_at DATETIME)");
            st.execute("CREATE TABLE IF NOT EXISTS sales ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, sale_date DATETIME, cashier_id INT, "
                + "payment_type VARCHAR(20), total_amount DECIMAL(10,2), "
                + "amount_paid DECIMAL(10,2), receipt_no VARCHAR(30), mpesa_reference VARCHAR(30))");
            st.execute("CREATE TABLE IF NOT EXISTS sale_items ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, sale_id INT, product_id INT, "
                + "product_name VARCHAR(100), quantity INT, unit_price DECIMAL(10,2), "
                + "line_total DECIMAL(10,2))");
        }
    }

    @AfterAll
    static void clearProps() {
        System.clearProperty("db.url");
        System.clearProperty("db.user");
        System.clearProperty("db.password");
    }

    @BeforeEach
    void seed() throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement()) {
            st.execute("DELETE FROM sale_items");
            st.execute("DELETE FROM sales");
            st.execute("DELETE FROM stock");
            st.execute("DELETE FROM products");
            st.execute("DELETE FROM users");
            st.execute("ALTER TABLE sales ALTER COLUMN id RESTART WITH 1");
            st.execute("ALTER TABLE sale_items ALTER COLUMN id RESTART WITH 1");
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement u = c.prepareStatement(
                 "INSERT INTO users (id, username, password_hash, role, full_name, active) "
               + "VALUES (1,'cashier1','x','CASHIER','Test Cashier',1)");
             PreparedStatement p = c.prepareStatement(
                 "INSERT INTO products (id, category_id, name, sku, unit_price, unit) "
               + "VALUES (4, 2, 'DAP Fertilizer (50kg)', 'FERT-DAP-50', 3500.00, 'bag')");
             PreparedStatement s = c.prepareStatement(
                 "INSERT INTO stock (product_id, quantity_on_hand, reorder_level) "
               + "VALUES (4, 4, 5)")) {
            u.execute();
            p.execute();
            s.execute();
        }
    }

    @Test
    void validCashSaleDecrementsStockAndProducesReceipt() throws SQLException {
        CartItem line = new CartItem(4, "DAP Fertilizer (50kg)", "FERT-DAP-50",
            new BigDecimal("3500.00"), 2);

        Sale sale = saleDao.checkout(1, PaymentType.CASH, new BigDecimal("7000.00"), null,
            List.of(line));

        assertEquals(new BigDecimal("7000.00"), sale.getTotalAmount());
        assertNotNull(sale.getReceiptNo());
        assertTrue(sale.getReceiptNo().startsWith("RCP-"),
            "receipt should start with RCP- but was " + sale.getReceiptNo());
        assertEquals(2, stockOf(4), "stock should drop from 4 to 2");
        assertEquals(1, salesCount(), "exactly one sale row");
        assertEquals(1, itemsCount(), "exactly one line item");
    }

    @Test
    void saleDateUsesBusinessTimezoneAndMatchesStoredDatetime() throws SQLException {
        TimeZone originalTimeZone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Honolulu"));
            LocalDateTime earliest = BusinessTime.now();

            Sale sale = saleDao.checkout(1, PaymentType.CASH, new BigDecimal("3500.00"),
                null, List.of(new CartItem(4, "DAP Fertilizer (50kg)", "FERT-DAP-50",
                    new BigDecimal("3500.00"), 1)));

            LocalDateTime latest = BusinessTime.now();
            assertTrue(!sale.getSaleDate().isBefore(earliest)
                    && !sale.getSaleDate().isAfter(latest),
                    "sale date should use the Africa/Nairobi business clock");
            assertEquals(sale.getSaleDate(), storedSaleDate(sale.getId()),
                    "stored DATETIME should match the sale's business-local time");
        } finally {
            TimeZone.setDefault(originalTimeZone);
        }
    }

    @Test
    void saleExceedingStockRollsBackAtomically() throws SQLException {
        // Stock is 4; try to sell 5 -> must throw and roll back.
        CartItem line = new CartItem(4, "DAP Fertilizer (50kg)", "FERT-DAP-50",
            new BigDecimal("3500.00"), 5);

        SQLException ex = assertThrows(SQLException.class, () ->
            saleDao.checkout(1, PaymentType.CASH, new BigDecimal("17500.00"), null,
                List.of(line)));
        assertTrue(ex.getMessage().toLowerCase().contains("insufficient stock"),
            "message should mention insufficient stock: " + ex.getMessage());

        // Rollback guarantees: nothing changed.
        assertEquals(4, stockOf(4), "stock must be unchanged after rollback");
        assertEquals(0, salesCount(), "no sale row after rollback");
        assertEquals(0, itemsCount(), "no line item after rollback");
    }

    @Test
    void cashUnderTenderRejectedBeforeDatabase() throws SQLException {
        CartItem line = new CartItem(4, "DAP Fertilizer (50kg)", "FERT-DAP-50",
            new BigDecimal("3500.00"), 1);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
            saleDao.checkout(1, PaymentType.CASH, new BigDecimal("3000.00"), null,
                List.of(line)));
        assertTrue(ex.getMessage().toLowerCase().contains("cash"));

        assertEquals(4, stockOf(4), "no DB write should have happened");
        assertEquals(0, salesCount());
    }

    @Test
    void mpesaExactAmountSaleSucceeds() throws SQLException {
        CartItem line = new CartItem(4, "DAP Fertilizer (50kg)", "FERT-DAP-50",
            new BigDecimal("3500.00"), 1);

        Sale sale = saleDao.checkout(1, PaymentType.MPESA, new BigDecimal("3500.00"),
            "QGH7KX9L21", List.of(line));

        assertEquals(new BigDecimal("3500.00"), sale.getTotalAmount());
        assertEquals("QGH7KX9L21", sale.getMpesaReference());
        assertEquals(3, stockOf(4));
        assertEquals(1, salesCount());
    }

    @Test
    void mpesaMismatchedAmountRejected() throws SQLException {
        CartItem line = new CartItem(4, "DAP Fertilizer (50kg)", "FERT-DAP-50",
            new BigDecimal("3500.00"), 1);

        assertThrows(IllegalArgumentException.class, () ->
            saleDao.checkout(1, PaymentType.MPESA, new BigDecimal("3400.00"),
                "REF1", List.of(line)));

        assertEquals(4, stockOf(4));
        assertEquals(0, salesCount());
    }

    // ---- helpers -------------------------------------------------------

    private int stockOf(int productId) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT quantity_on_hand FROM stock WHERE product_id = ?")) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    private int salesCount() throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM sales")) {
            return rs.next() ? rs.getInt(1) : -1;
        }
    }

    private int itemsCount() throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM sale_items")) {
            return rs.next() ? rs.getInt(1) : -1;
        }
    }

    private LocalDateTime storedSaleDate(int saleId) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT sale_date FROM sales WHERE id = ?")) {
            ps.setInt(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getObject(1, LocalDateTime.class) : null;
            }
        }
    }
}
