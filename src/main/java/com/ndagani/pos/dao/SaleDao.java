package com.ndagani.pos.dao;

import com.ndagani.pos.model.CartItem;
import com.ndagani.pos.model.PaymentType;
import com.ndagani.pos.model.Sale;
import com.ndagani.pos.model.SaleItem;
import com.ndagani.pos.util.BusinessTime;
import com.ndagani.pos.util.DatabaseConnection;
import com.ndagani.pos.viewmodel.SaleReceipt;
import com.ndagani.pos.viewmodel.SalesByPaymentRow;
import com.ndagani.pos.viewmodel.SalesByProductRow;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC data-access object for the {@code sales} and {@code sale_items}
 * tables.
 *
 * <p>The headline method is {@link #checkout}, which performs the complete
 * sale - stock decrement, sale header, every line item and receipt-number
 * generation - inside <em>one</em> database transaction. If anything fails
 * (insufficient stock, a database error, an invalid quantity) the whole
 * transaction is rolled back, no receipt is generated, and the stock figure
 * is left untouched. This is what stops the case-study "12 in the book, 4 on
 * the shelf" discrepancy from ever recurring.</p>
 *
 * <p>The report methods ({@link #dailyTotal}, {@link #salesByProduct},
 * {@link #salesByPaymentType}) feed the Swing back-office Reports panel.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class SaleDao {

    /**
     * Completes a sale atomically.
     *
     * <p>Steps, all inside one transaction with auto-commit off:</p>
     * <ol>
     *   <li>validate the cart (non-empty, every quantity &gt; 0) and the
     *       payment (cash must cover the total; M-Pesa must be exact and
     *       carry a reference);</li>
     *   <li>for each line, {@code SELECT ... FOR UPDATE} the stock row, check
     *       sufficiency and decrement it;</li>
     *   <li>insert the {@code sales} header (with a placeholder receipt),
     *       fetch the generated id, then set {@code receipt_no} to
     *       {@code RCP-} + (id + 100000) so receipts are sequential and
     *       unique;</li>
     *   <li>insert every {@code sale_items} row, copying name and price onto
     *       the line so historic receipts survive later edits;</li>
     *   <li>{@code COMMIT}.</li>
     * </ol>
     *
     * <p>On <em>any</em> exception the transaction is rolled back and the
     * exception re-thrown; the caller shows the message and no receipt is
     * produced.</p>
     *
     * @param cashierId      the logged-in user id
     * @param paymentType    CASH or MPESA
     * @param amountPaid     the amount tendered (cash) or the M-Pesa amount
     * @param mpesaReference the Safaricom transaction code (M-Pesa only)
     * @param cart           the cart lines
     * @return the persisted {@link Sale} with id, receipt number and total
     * @throws IllegalArgumentException if the cart or payment fails validation
     *         (no database access has happened yet)
     * @throws SQLException if stock is insufficient or any database operation
     *         fails - the transaction has been rolled back
     */
    public Sale checkout(int cashierId, PaymentType paymentType,
                         BigDecimal amountPaid, String mpesaReference,
                         List<CartItem> cart)
            throws SQLException {

        // ---- 1. pre-transaction validation (no DB writes yet) ----------
        if (cart == null || cart.isEmpty()) {
            throw new IllegalArgumentException("The cart is empty - nothing to check out.");
        }
        for (CartItem line : cart) {
            if (line.getQuantity() <= 0) {
                throw new IllegalArgumentException(
                    "Quantity for " + line.getProductName()
                    + " must be at least 1.");
            }
        }
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem line : cart) {
            total = total.add(line.getLineTotal());
        }
        validatePayment(paymentType, amountPaid, mpesaReference, total);

        Connection conn = null;
        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false);

            // ---- 2. decrement stock for every line, locked & checked ----
            for (CartItem line : cart) {
                StockDao.decrement(conn, line.getProductId(), line.getQuantity());
            }

            // ---- 3. insert the sale header with a placeholder receipt ----
            int saleId;
            LocalDateTime saleDate = BusinessTime.now();
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO sales (sale_date, cashier_id, payment_type, "
                  + "total_amount, amount_paid, receipt_no, mpesa_reference) "
                  + "VALUES (?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setObject(1, saleDate);
                ps.setInt(2, cashierId);
                ps.setString(3, paymentType.name());
                ps.setBigDecimal(4, total);
                ps.setBigDecimal(5, amountPaid);
                ps.setString(6, "TMP-" + System.nanoTime());   // unique placeholder
                if (paymentType == PaymentType.MPESA) {
                    ps.setString(7, mpesaReference);
                } else {
                    ps.setNull(7, java.sql.Types.VARCHAR);
                }
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Sale insert returned no id.");
                    }
                    saleId = keys.getInt(1);
                }
            }

            // ---- 4. set the real, sequential receipt number ----
            String receiptNo = String.format("RCP-%06d", saleId + 100000);
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE sales SET receipt_no=? WHERE id=?")) {
                ps.setString(1, receiptNo);
                ps.setInt(2, saleId);
                ps.executeUpdate();
            }

            // ---- 5. insert the sale items ----
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO sale_items (sale_id, product_id, product_name, "
                  + "quantity, unit_price, line_total) VALUES (?,?,?,?,?,?)")) {
                for (CartItem line : cart) {
                    ps.setInt(1, saleId);
                    ps.setInt(2, line.getProductId());
                    ps.setString(3, line.getProductName());
                    ps.setInt(4, line.getQuantity());
                    ps.setBigDecimal(5, line.getUnitPrice());
                    ps.setBigDecimal(6, line.getLineTotal());
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            conn.commit();

            // ---- build the returned Sale object ----
            Sale sale = new Sale();
            sale.setId(saleId);
            sale.setCashierId(cashierId);
            sale.setPaymentType(paymentType);
            sale.setTotalAmount(total);
            sale.setAmountPaid(amountPaid);
            sale.setReceiptNo(receiptNo);
            sale.setMpesaReference(paymentType == PaymentType.MPESA ? mpesaReference : null);
            sale.setSaleDate(saleDate);
            return sale;

        } catch (SQLException | RuntimeException ex) {
            // ---- rollback EVERYTHING on any failure ----
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException rb) {
                    ex.addSuppressed(rb);
                }
            }
            throw ex;
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);   // return to pool/default state
                } catch (SQLException ignore) {
                    // best-effort
                }
                conn.close();
            }
        }
    }

    /**
     * Payment-rule validation, run before the transaction opens so a bad
     * request never touches the database.
     *
     * @throws IllegalArgumentException with a clear, UI-friendly message
     */
    private void validatePayment(PaymentType type, BigDecimal amountPaid,
                                 String mpesaReference, BigDecimal total) {
        if (type == null) {
            throw new IllegalArgumentException("Select a payment method.");
        }
        if (amountPaid == null || amountPaid.signum() < 0) {
            throw new IllegalArgumentException("Enter a valid amount paid.");
        }
        if (type == PaymentType.CASH) {
            if (amountPaid.compareTo(total) < 0) {
                throw new IllegalArgumentException(
                    "Cash amount (KSh " + amountPaid
                    + ") is less than the total (KSh " + total + ").");
            }
        } else { // MPESA
            if (mpesaReference == null || mpesaReference.isBlank()) {
                throw new IllegalArgumentException(
                    "Enter the M-Pesa transaction reference.");
            }
            if (amountPaid.compareTo(total) != 0) {
                throw new IllegalArgumentException(
                    "For M-Pesa the amount paid (KSh " + amountPaid
                    + ") must equal the total (KSh " + total + ").");
            }
        }
    }

    // ------------------------------------------------------------------
    //  Reports
    // ------------------------------------------------------------------

    /**
     * Total value of sales on one calendar day (the back-office
     * "daily sales total").
     *
     * @param day the date to sum; null means today
     * @return the sum, or {@code BigDecimal.ZERO} if no sales
     * @throws SQLException on database error
     */
    public BigDecimal dailyTotal(LocalDate day) throws SQLException {
        LocalDate d = day == null ? BusinessTime.today() : day;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT COALESCE(SUM(total_amount),0) FROM sales "
               + "WHERE DATE(sale_date) = ?")) {
            ps.setDate(1, Date.valueOf(d));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            }
        }
    }

    /**
     * Number and value of sales on one day.
     *
     * @param day the date; null means today
     * @return {@code [count, total]}
     * @throws SQLException on database error
     */
    public BigDecimal[] dailySummary(LocalDate day) throws SQLException {
        LocalDate d = day == null ? BusinessTime.today() : day;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT COUNT(*), COALESCE(SUM(total_amount),0) FROM sales "
               + "WHERE DATE(sale_date) = ?")) {
            ps.setDate(1, Date.valueOf(d));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new BigDecimal[] {
                        BigDecimal.valueOf(rs.getInt(1)),
                        rs.getBigDecimal(2)
                    };
                }
            }
        }
        return new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO };
    }

    /**
     * Revenue and units sold per product in a date range
     * (the "sales by product" report).
     *
     * @param from inclusive start (null = no lower bound)
     * @param to   inclusive end (null = no upper bound)
     * @return one row per product that sold, ordered by revenue desc
     * @throws SQLException on database error
     */
    public List<SalesByProductRow> salesByProduct(LocalDate from, LocalDate to)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
              "SELECT si.product_id, si.product_name, p.sku, "
            + "       SUM(si.quantity) AS qty, SUM(si.line_total) AS revenue "
            + "FROM sale_items si JOIN products p ON p.id = si.product_id ");
        if (from != null || to != null) {
            sql.append("JOIN sales s ON s.id = si.sale_id WHERE ");
            if (from != null) {
                sql.append("DATE(s.sale_date) >= ? ");
            }
            if (from != null && to != null) {
                sql.append("AND ");
            }
            if (to != null) {
                sql.append("DATE(s.sale_date) <= ? ");
            }
        }
        sql.append("GROUP BY si.product_id, si.product_name, p.sku "
                 + "ORDER BY revenue DESC");
        List<SalesByProductRow> out = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (from != null) ps.setDate(i++, Date.valueOf(from));
            if (to != null)   ps.setDate(i++, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new SalesByProductRow(
                        rs.getInt("product_id"),
                        rs.getString("product_name"),
                        rs.getString("sku"),
                        rs.getInt("qty"),
                        rs.getBigDecimal("revenue")));
                }
            }
        }
        return out;
    }

    /**
     * Sales count and total per payment type in a date range
     * (the "sales by payment type" report).
     *
     * @param from inclusive start (null = no lower bound)
     * @param to   inclusive end (null = no upper bound)
     * @return one row per payment type that occurred
     * @throws SQLException on database error
     */
    public List<SalesByPaymentRow> salesByPaymentType(LocalDate from, LocalDate to)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
              "SELECT payment_type, COUNT(*) AS cnt, COALESCE(SUM(total_amount),0) AS total "
            + "FROM sales ");
        if (from != null || to != null) {
            sql.append("WHERE ");
            if (from != null) sql.append("DATE(sale_date) >= ? ");
            if (from != null && to != null) sql.append("AND ");
            if (to != null)   sql.append("DATE(sale_date) <= ? ");
        }
        sql.append("GROUP BY payment_type ORDER BY total DESC");
        List<SalesByPaymentRow> out = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (from != null) ps.setDate(i++, Date.valueOf(from));
            if (to != null)   ps.setDate(i++, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new SalesByPaymentRow(
                        PaymentType.fromString(rs.getString("payment_type")),
                        rs.getInt("cnt"),
                        rs.getBigDecimal("total")));
                }
            }
        }
        return out;
    }

    /**
     * Loads a sale with its items and cashier name for the receipt display.
     *
     * @param saleId the sale id
     * @return the full receipt, or {@code null} if not found
     * @throws SQLException on database error
     */
    public SaleReceipt receiptDetails(int saleId) throws SQLException {
        String headerSql =
              "SELECT s.id, s.receipt_no, s.sale_date, s.payment_type, "
            + "       s.total_amount, s.amount_paid, s.mpesa_reference, "
            + "       u.full_name AS cashier_name "
            + "FROM sales s JOIN users u ON u.id = s.cashier_id "
            + "WHERE s.id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(headerSql)) {
            ps.setInt(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                List<SaleItem> items = loadItems(c, saleId);
                return new SaleReceipt(
                    rs.getInt("id"),
                    rs.getString("receipt_no"),
                    rs.getObject("sale_date", LocalDateTime.class),
                    rs.getString("cashier_name"),
                    PaymentType.fromString(rs.getString("payment_type")),
                    rs.getBigDecimal("total_amount"),
                    rs.getBigDecimal("amount_paid"),
                    rs.getString("mpesa_reference"),
                    items);
            }
        }
    }

    /** Loads the most recently completed sale's full receipt (for the POS success dialog). */
    public SaleReceipt latestReceipt() throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT id FROM sales ORDER BY id DESC LIMIT 1")) {
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return receiptDetails(rs.getInt(1));
                }
            }
        }
        return null;
    }

    private List<SaleItem> loadItems(Connection c, int saleId) throws SQLException {
        List<SaleItem> items = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, sale_id, product_id, product_name, quantity, "
              + "unit_price, line_total FROM sale_items WHERE sale_id = ? "
              + "ORDER BY id")) {
            ps.setInt(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SaleItem it = new SaleItem();
                    it.setId(rs.getInt("id"));
                    it.setSaleId(rs.getInt("sale_id"));
                    it.setProductId(rs.getInt("product_id"));
                    it.setProductName(rs.getString("product_name"));
                    it.setQuantity(rs.getInt("quantity"));
                    it.setUnitPrice(rs.getBigDecimal("unit_price"));
                    it.setLineTotal(rs.getBigDecimal("line_total"));
                    items.add(it);
                }
            }
        }
        return items;
    }

}
