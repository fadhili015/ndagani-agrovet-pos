package com.ndagani.pos.util;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Central source of JDBC {@link Connection}s for every DAO and for the RMI
 * server implementation.
 *
 * <p>Connection settings are read, in priority order, from:</p>
 * <ol>
 *   <li>JVM system properties ({@code -Ddb.url}, {@code -Ddb.user},
 *       {@code -Ddb.password});</li>
 *   <li>the {@code db.properties} file on the classpath;</li>
 *   <li>hard-coded defaults (localhost:3306/ndagani_pos, root, no password)
 *       that match the demonstration machine.</li>
 * </ol>
 *
 * <p>Each call to {@link #getConnection()} opens a fresh physical
 * connection. DAOs are responsible for closing it (typically in a
 * try-with-resources). {@link com.ndagani.pos.dao.SaleDao#checkout} calls
 * {@link Connection#setAutoCommit(boolean)} to wrap the whole sale in
 * one transaction.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public final class DatabaseConnection {

    /** Hard-coded fallback URL (root / no password, as assumed for the demo). */
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/ndagani_pos"
            + "?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";

    private static final Properties PROPERTIES = loadProperties();

    private DatabaseConnection() {
        // utility class - not instantiable
    }

    /**
     * Opens a new JDBC connection to the {@code ndagani_pos} database.
     *
     * @return an open connection; callers must close it
     * @throws SQLException if the database is unreachable or the credentials
     *         are wrong
     */
    public static Connection getConnection() throws SQLException {
        // JDBC 4 auto-registration: Connector/J ships a META-INF/services
        // entry, so DriverManager finds it without Class.forName. We still
        // touch the class defensively for older class-path setups.
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException(
                "MySQL JDBC driver (com.mysql:mysql-connector-j) is not on the classpath.",
                e);
        }
        String url  = resolve("db.url",      DEFAULT_URL);
        String user = resolve("db.user",     DEFAULT_USER);
        String pwd  = resolve("db.password", DEFAULT_PASSWORD);
        return DriverManager.getConnection(url, user, pwd);
    }

    /**
     * Quick connectivity probe used by the back-office "Synchronization"
     * panel and by the RMI server on start-up.
     *
     * @return a short human-readable status line
     */
    public static String ping() {
        try (Connection c = getConnection()) {
            return "Connected to " + c.getCatalog() + " @ " + c.getMetaData().getURL();
        } catch (SQLException e) {
            return "Database unavailable: " + e.getMessage();
        }
    }

    /**
     * Resolves a setting: system property first, then the properties file,
     * then the supplied default.
     */
    private static String resolve(String key, String fallback) {
        String sys = System.getProperty(key);
        if (sys != null && !sys.isBlank()) {
            return sys;
        }
        String fromFile = PROPERTIES.getProperty(key);
        if (fromFile != null && !fromFile.isBlank()) {
            return fromFile;
        }
        return fallback;
    }

    private static Properties loadProperties() {
        Properties props = new Properties();
        try (InputStream in =
                 DatabaseConnection.class.getClassLoader()
                     .getResourceAsStream("db.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            // not fatal - fall back to defaults
            System.err.println("[DatabaseConnection] could not read db.properties: "
                               + e.getMessage());
        }
        return props;
    }
}
