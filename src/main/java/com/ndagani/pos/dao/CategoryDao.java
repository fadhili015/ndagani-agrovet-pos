package com.ndagani.pos.dao;

import com.ndagani.pos.model.Category;
import com.ndagani.pos.util.DatabaseConnection;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC data-access object for the {@code categories} table.
 *
 * <p>Categories drive the left-hand list in the JavaFX POS client and the
 * drop-down in the Swing product manager. The four seed categories - Seeds,
 * Fertilizer, Animal Feeds and Veterinary Drugs - match the product lines
 * named in the case study.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class CategoryDao {

    /**
     * Lists all categories ordered by name.
     *
     * @return all categories
     * @throws SQLException on database error
     */
    public List<Category> findAll() throws SQLException {
        List<Category> out = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                 "SELECT id, name, description FROM categories ORDER BY name")) {
            while (rs.next()) {
                Category cat = new Category();
                cat.setId(rs.getInt("id"));
                cat.setName(rs.getString("name"));
                cat.setDescription(rs.getString("description"));
                out.add(cat);
            }
        }
        return out;
    }
}
