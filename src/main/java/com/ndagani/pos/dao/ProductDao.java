package com.ndagani.pos.dao;

import com.ndagani.pos.model.Product;
import com.ndagani.pos.util.DatabaseConnection;
import com.ndagani.pos.viewmodel.ProductCatalogRow;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC data-access object for the {@code products} table.
 *
 * <p>Serves the JavaFX POS product grid (list by category, free-text search)
 * and the Swing back-office product manager (add, edit). The RMI
 * head-office service updates prices through
 * {@link #updatePrice(int, BigDecimal)}.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class ProductDao {

    private static final String SELECT_COLS =
            "SELECT id, category_id, name, sku, unit_price, unit FROM products";

    /**
     * Lists all products ordered by name.
     *
     * @return all products
     * @throws SQLException on database error
     */
    public List<Product> findAll() throws SQLException {
        return query(SELECT_COLS + " ORDER BY name");
    }

    /**
     * Lists every product joined with its category name and its current
     * on-hand stock, in one query, for the JavaFX POS product grid.
     *
     * @return one {@link ProductCatalogRow} per product
     * @throws SQLException on database error
     */
    public List<ProductCatalogRow> findAllCatalog() throws SQLException {
        String sql =
              "SELECT p.id, p.name, p.sku, c.name AS category, p.unit_price, p.unit, "
            + "       COALESCE(s.quantity_on_hand, 0) AS qty "
            + "FROM products p "
            + "JOIN categories c ON c.id = p.category_id "
            + "LEFT JOIN stock s ON s.product_id = p.id "
            + "ORDER BY c.name, p.name";
        List<ProductCatalogRow> out = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(new ProductCatalogRow(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("sku"),
                        rs.getString("category"),
                        rs.getBigDecimal("unit_price"),
                        rs.getString("unit"),
                        rs.getInt("qty")));
            }
        }
        return out;
    }

    /**
     * Lists the products in one category.
     *
     * @param categoryId the category id
     * @return the matching products, ordered by name
     * @throws SQLException on database error
     */
    public List<Product> findByCategory(int categoryId) throws SQLException {
        List<Product> out = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 SELECT_COLS + " WHERE category_id = ? ORDER BY name")) {
            ps.setInt(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapRow(rs));
                }
            }
        }
        return out;
    }

    /**
     * Free-text search across name and SKU, case-insensitive.
     *
     * @param term the search term (e.g. "DAP", "seed", "SED-MAZ")
     * @return matching products
     * @throws SQLException on database error
     */
    public List<Product> search(String term) throws SQLException {
        if (term == null || term.isBlank()) {
            return findAll();
        }
        String like = "%" + term.trim() + "%";
        List<Product> out = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 SELECT_COLS + " WHERE name LIKE ? OR sku LIKE ? ORDER BY name")) {
            ps.setString(1, like);
            ps.setString(2, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapRow(rs));
                }
            }
        }
        return out;
    }

    /**
     * Loads one product by id.
     *
     * @param id the product id
     * @return the product, or {@code null} if not found
     * @throws SQLException on database error
     */
    public Product findById(int id) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT_COLS + " WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    /**
     * Inserts a new product into the catalogue.
     *
     * @param p the product to insert
     * @return the new database id
     * @throws SQLException on duplicate SKU or database error
     */
    public int insert(Product p) throws SQLException {
        String sql = "INSERT INTO products (category_id, name, sku, unit_price, unit) "
                   + "VALUES (?,?,?,?,?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, p.getCategoryId());
            ps.setString(2, p.getName());
            ps.setString(3, p.getSku());
            ps.setBigDecimal(4, p.getUnitPrice());
            ps.setString(5, p.getUnit());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    p.setId(id);
                    return id;
                }
            }
            throw new SQLException("Insert failed, no id obtained.");
        }
    }

    /**
     * Updates an existing product's editable fields (used by the Swing
     * product manager). Stock is NOT touched here.
     *
     * @param p the product with new values; id identifies the row
     * @return {@code true} if a row was updated
     * @throws SQLException on duplicate SKU or database error
     */
    public boolean update(Product p) throws SQLException {
        String sql = "UPDATE products SET category_id=?, name=?, sku=?, unit_price=?, unit=? "
                   + "WHERE id=?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, p.getCategoryId());
            ps.setString(2, p.getName());
            ps.setString(3, p.getSku());
            ps.setBigDecimal(4, p.getUnitPrice());
            ps.setString(5, p.getUnit());
            ps.setInt(6, p.getId());
            return ps.executeUpdate() > 0;
        }
    }

    /**
     * Updates the unit price of one product.
     *
     * <p>Called by the RMI head-office service when it publishes a new price,
     * and by the Swing product manager. JavaFX clients that poll the RMI
     * service see the new price on their next refresh.</p>
     *
     * @param productId the product id
     * @param newPrice  the new unit price
     * @return {@code true} if a row was updated
     * @throws SQLException on database error
     */
    public boolean updatePrice(int productId, BigDecimal newPrice) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "UPDATE products SET unit_price=? WHERE id=?")) {
            ps.setBigDecimal(1, newPrice);
            ps.setInt(2, productId);
            return ps.executeUpdate() > 0;
        }
    }

    // ---- helpers --------------------------------------------------------

    private List<Product> query(String sql) throws SQLException {
        List<Product> out = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                out.add(mapRow(rs));
            }
        }
        return out;
    }

    private Product mapRow(ResultSet rs) throws SQLException {
        Product p = new Product();
        p.setId(rs.getInt("id"));
        p.setCategoryId(rs.getInt("category_id"));
        p.setName(rs.getString("name"));
        p.setSku(rs.getString("sku"));
        p.setUnitPrice(rs.getBigDecimal("unit_price"));
        p.setUnit(rs.getString("unit"));
        return p;
    }
}
