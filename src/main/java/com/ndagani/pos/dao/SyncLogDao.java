package com.ndagani.pos.dao;

import com.ndagani.pos.model.SyncLog;
import com.ndagani.pos.util.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC data-access object for the {@code sync_log} table.
 *
 * <p>Every RMI synchronisation between a client and the head-office service
 * leaves a row here. The Swing back-office "Synchronization" panel lists the
 * recent rows so the administrator can audit "completed at 14:32, 18 prices
 * updated".</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class SyncLogDao {

    /**
     * Records one synchronisation event.
     *
     * @param client    who synchronised (e.g. {@code "JAVAFX-POS"})
     * @param direction {@code PULL} (client fetched) or {@code PUSH} (client sent)
     * @param summary   human-readable summary
     * @param status    {@code SUCCESS} or {@code FAILED}
     * @return the new row id
     * @throws SQLException on database error
     */
    public int insert(String client, String direction, String summary, String status)
            throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "INSERT INTO sync_log (synced_at, client, direction, summary, status) "
               + "VALUES (NOW(),?,?,?,?)",
                 java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, client);
            ps.setString(2, direction);
            ps.setString(3, summary);
            ps.setString(4, status);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new SQLException("Sync log insert returned no id.");
        }
    }

    /**
     * Lists the most recent synchronisation events.
     *
     * @param limit maximum rows to return
     * @return the events, newest first
     * @throws SQLException on database error
     */
    public List<SyncLog> findRecent(int limit) throws SQLException {
        List<SyncLog> out = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT id, synced_at, client, direction, summary, status "
               + "FROM sync_log ORDER BY synced_at DESC, id DESC LIMIT ?")) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SyncLog log = new SyncLog();
                    log.setId(rs.getInt("id"));
                    Timestamp ts = rs.getTimestamp("synced_at");
                    log.setSyncedAt(ts == null ? null : ts.toLocalDateTime());
                    log.setClient(rs.getString("client"));
                    log.setDirection(rs.getString("direction"));
                    log.setSummary(rs.getString("summary"));
                    log.setStatus(rs.getString("status"));
                    out.add(log);
                }
            }
        }
        return out;
    }
}
