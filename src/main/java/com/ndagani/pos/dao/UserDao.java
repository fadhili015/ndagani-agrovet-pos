package com.ndagani.pos.dao;

import com.ndagani.pos.model.User;
import com.ndagani.pos.model.UserRole;
import com.ndagani.pos.util.DatabaseConnection;
import com.ndagani.pos.util.PasswordUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC data-access object for the {@code users} table.
 *
 * <p>Used by the JavaFX login screen and the Swing back-office login dialog
 * to authenticate a username + password against the stored SHA-256 hash, and
 * by the back office to list and manage accounts.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class UserDao {

    private static final String SELECT_BY_USERNAME =
            "SELECT id, username, password_hash, role, full_name, active "
          + "FROM users WHERE username = ?";

    /**
     * Authenticates a login attempt.
     *
     * <p>Looks up the user by username, then verifies the supplied
     * plain-text password against the stored SHA-256 hash with
     * {@link PasswordUtil#verify}. Inactive accounts cannot log in.</p>
     *
     * @param username the typed username
     * @param password the typed plain-text password
     * @return the matching {@link User} with role and id populated, or
     *         {@code null} if the username is unknown, the password is wrong,
     *         or the account is inactive
     * @throws SQLException if the database is unreachable
     */
    public User authenticate(String username, String password) throws SQLException {
        if (username == null || password == null) {
            return null;
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT_BY_USERNAME)) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;                       // unknown username
                }
                String storedHash = rs.getString("password_hash");
                boolean active = rs.getBoolean("active");
                if (!active || !PasswordUtil.verify(password, storedHash)) {
                    return null;                       // inactive or bad password
                }
                return mapRow(rs);
            }
        }
    }

    /**
     * Loads a single user by primary key (used to resolve cashier names on
     * reports).
     *
     * @param id the user id
     * @return the user, or {@code null} if not found
     * @throws SQLException on database error
     */
    public User findById(int id) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT id, username, password_hash, role, full_name, active "
               + "FROM users WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    /**
     * Lists every user (back-office user management).
     *
     * @return all users, ordered by id
     * @throws SQLException on database error
     */
    public List<User> findAll() throws SQLException {
        List<User> out = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                 "SELECT id, username, password_hash, role, full_name, active "
               + "FROM users ORDER BY id")) {
            while (rs.next()) {
                out.add(mapRow(rs));
            }
        }
        return out;
    }

    /**
     * Inserts a new user, hashing the password with SHA-256.
     *
     * @param user     the user (role, username, fullName must be set)
     * @param password the plain-text password to hash and store
     * @return the new database id
     * @throws SQLException on duplicate username or database error
     */
    public int insert(User user, String password) throws SQLException {
        String sql = "INSERT INTO users (username, password_hash, role, full_name, active) "
                   + "VALUES (?,?,?,?,?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, PasswordUtil.hash(password));
            ps.setString(3, user.getRole().name());
            ps.setString(4, user.getFullName());
            ps.setInt(5, user.isActive() ? 1 : 0);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    user.setId(id);
                    return id;
                }
            }
            throw new SQLException("Insert failed, no id obtained.");
        }
    }

    /** Maps one ResultSet row to a {@link User}. */
    private User mapRow(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getInt("id"));
        u.setUsername(rs.getString("username"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRole(UserRole.fromString(rs.getString("role")));
        u.setFullName(rs.getString("full_name"));
        u.setActive(rs.getBoolean("active"));
        return u;
    }
}
