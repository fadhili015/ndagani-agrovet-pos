package com.ndagani.pos.model;

import java.time.LocalDateTime;

/**
 * A row in the {@code sync_log} table — every RMI synchronisation between
 * a client and the head-office service leaves a trace here.
 *
 * <p>The administrator's Swing back office lists these rows so that
 * "Synchronization completed at 14:32, 18 prices updated" can be
 * audited later. {@code direction} is {@code PULL} when the client
 * fetched data from head office and {@code PUSH} when it sent data
 * up.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class SyncLog {

    private int id;
    private LocalDateTime syncedAt;
    private String client;
    private String direction;
    private String summary;
    private String status;

    public SyncLog() {
    }

    public SyncLog(int id, LocalDateTime syncedAt, String client,
                   String direction, String summary, String status) {
        this.id = id;
        this.syncedAt = syncedAt;
        this.client = client;
        this.direction = direction;
        this.summary = summary;
        this.status = status;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public LocalDateTime getSyncedAt() { return syncedAt; }
    public void setSyncedAt(LocalDateTime syncedAt) { this.syncedAt = syncedAt; }

    public String getClient() { return client; }
    public void setClient(String client) { this.client = client; }

    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public String toString() {
        return "SyncLog{" + syncedAt + ", " + client + ", " + status + '}';
    }
}
