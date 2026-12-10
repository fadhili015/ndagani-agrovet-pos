package com.ndagani.pos.dao;

import com.ndagani.pos.model.Stock;
import com.ndagani.pos.util.DatabaseConnection;
import com.ndagani.pos.viewmodel.StockViewRow;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC data-access object for the {@code stock} table.
 *
 * <p>One row per product. {@link #findAllWithProduct()} drives the
 * supervisor's JavaFX stock screen and the back-office stock panel.
 * {@link #setPhysicalCount(int, int)} is the "synchronise stock with the
 * shelf" action a supervisor performs after a Saturday count.</p>
 *
 * <p>The package-private {@link #decrement(Connection, int, int)} is called
 * by {@link SaleDao#checkout} <em>inside that sale's transaction</em> so the
 * stock decrement and the sale row are committed atomically.</p>
 *
 * @author FADHILI MUTHURI
 */
public class StockDao {

    /**
     * Loads the stock row for one product.
     *
     * @param productId the product id
     * @return the {@link Stock}, or {@code null} if none exists
     * @throws SQLException on database error
     */
    public Stock findByProduct(int productId) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT product_id, quantity_on_hand, reorder_level, "
               + "last_updated_at, last_counted_at FROM stock WHERE product_id = ?")) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    /**
     * Lists every product's stock joined with catalogue details, for the
     * stock screens.
     *
     * @return one {@link StockViewRow} per product
     * @throws SQLException on database error
     */
    public List<StockViewRow> findAllWithProduct() throws SQLException {
        String sql =
      "SELECT p.id AS product_id, p.name AS product_name, p.sku, c.name AS category, "
    + "       p.unit, COALESCE(s.quantity_on_hand, 0) AS quantity_on_hand, "
    + "       COALESCE(s.reorder_level, 5) AS reorder_level, "
    + "       s.last_updated_at, s.last_counted_at "
    + "FROM products p "
    + "JOIN categories c ON c.id = p.category_id "
    + "LEFT JOIN stock s ON s.product_id = p.id "
    + "ORDER BY c.name, p.name";
        List<StockViewRow> out = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(new StockViewRow(
                        rs.getInt("product_id"),
                        rs.getString("product_name"),
                        rs.getString("sku"),
                        rs.getString("category"),
                        rs.getString("unit"),
                        rs.getInt("quantity_on_hand"),
                        rs.getInt("reorder_level"),
                        toLdt(rs.getTimestamp("last_updated_at")),
                        toLdt(rs.getTimestamp("last_counted_at"))));
            }
        }
        return out;
    }

    /**
     * Products at or below their reorder level - shown highlighted in the
     * stock screens.
     *
     * @return the low-stock rows
     * @throws SQLException on database error
     */
    public List<StockViewRow> reorderCandidates() throws SQLException {
        return findAllWithProduct().stream()
                .filter(StockViewRow::isLow)
                .toList();
    }

    /**
     * Sets the physical quantity after a manual count (the supervisor
     * "synchronise stock" action). Updates {@code last_counted_at} and
     * {@code last_updated_at}.
     *
     * @param productId the product id
     * @param newQty    the counted quantity
     * @return {@code true} if a row was updated
     * @throws SQLException on database error
     */
    public boolean setPhysicalCount(int productId, int newQty) throws SQLException {
        if (newQty < 0) {
            throw new IllegalArgumentException("quantity cannot be negative");
        }
      try (Connection c = DatabaseConnection.getConnection();
     PreparedStatement ps = c.prepareStatement(
         "INSERT INTO stock "
       + "(product_id, quantity_on_hand, reorder_level, last_counted_at, last_updated_at) "
       + "VALUES (?, ?, 5, NOW(), NOW()) "
       + "ON DUPLICATE KEY UPDATE quantity_on_hand = VALUES(quantity_on_hand), "
       + "last_counted_at = NOW(), last_updated_at = NOW()")) {
    ps.setInt(1, productId);
    ps.setInt(2, newQty);
    return ps.executeUpdate() > 0;
}
    }

    /**
     * Atomically decrements stock <em>within a caller-owned transaction</em>.
     *
     * <p>Uses {@code SELECT ... FOR UPDATE} to lock the row so two concurrent
     * tills cannot oversell the last bag. Called only from
     * {@link SaleDao#checkout}; not part of the public DAO surface.</p>
     *
     * @param conn      the caller's transactional connection
     * @param productId the product to decrement
     * @param qty       how many to remove
     * @return the quantity on hand after decrement
     * @throws SQLException if the row is missing or stock is insufficient
     *         (SQLSTATE/-ish): the caller rolls back
     */
    static int decrement(Connection conn, int productId, int qty) throws SQLException {
        try (PreparedStatement lock = conn.prepareStatement(
                "SELECT quantity_on_hand FROM stock WHERE product_id = ? FOR UPDATE")) {
            lock.setInt(1, productId);
            try (ResultSet rs = lock.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException(
                        "No stock row for product " + productId);
                }
                int onHand = rs.getInt("quantity_on_hand");
                if (onHand < qty) {
                    throw new SQLException(
                        "Insufficient stock for product " + productId
                        + ": requested " + qty + ", available " + onHand);
                }
                int after = onHand - qty;
                try (PreparedStatement upd = conn.prepareStatement(
                        "UPDATE stock SET quantity_on_hand=?, last_updated_at=NOW() "
                      + "WHERE product_id=?")) {
                    upd.setInt(1, after);
                    upd.setInt(2, productId);
                    upd.executeUpdate();
                }
                return after;
            }
        }
    }

    private Stock mapRow(ResultSet rs) throws SQLException {
        Stock s = new Stock();
        s.setProductId(rs.getInt("product_id"));
        s.setQuantityOnHand(rs.getInt("quantity_on_hand"));
        s.setReorderLevel(rs.getInt("reorder_level"));
        s.setLastUpdatedAt(toLdt(rs.getTimestamp("last_updated_at")));
        s.setLastCountedAt(toLdt(rs.getTimestamp("last_counted_at")));
        return s;
    }

    private static LocalDateTime toLdt(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
