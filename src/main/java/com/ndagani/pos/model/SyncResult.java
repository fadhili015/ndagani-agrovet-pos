package com.ndagani.pos.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Map;

/**
 * A serialisable value object returned by the RMI head-office service to
 * a synchronising client.
 *
 * <p>RMI method return values must be {@link Serializable} so they can
 * travel over the wire between JVMs. This DTO bundles everything a client
 * might want from a single synchronisation call: the daily sales total,
 * the latest published prices keyed by product id, a stock snapshot
 * keyed by product id, and a human-readable status message.</p>
 *
 * <p>Immutable by convention; once built the fields are not mutated.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class SyncResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private final BigDecimal dailySalesTotal;
    private final Map<Integer, BigDecimal> priceUpdates;
    private final Map<Integer, Integer> stockSnapshot;
    private final String statusMessage;
    private final boolean success;
    private final String serverTimestamp;

    public SyncResult(boolean success, String statusMessage, String serverTimestamp,
                      BigDecimal dailySalesTotal,
                      Map<Integer, BigDecimal> priceUpdates,
                      Map<Integer, Integer> stockSnapshot) {
        this.success = success;
        this.statusMessage = statusMessage;
        this.serverTimestamp = serverTimestamp;
        this.dailySalesTotal = dailySalesTotal;
        this.priceUpdates = priceUpdates;
        this.stockSnapshot = stockSnapshot;
    }

    public boolean isSuccess() { return success; }
    public String getStatusMessage() { return statusMessage; }
    public String getServerTimestamp() { return serverTimestamp; }
    public BigDecimal getDailySalesTotal() { return dailySalesTotal; }
    public Map<Integer, BigDecimal> getPriceUpdates() { return priceUpdates; }
    public Map<Integer, Integer> getStockSnapshot() { return stockSnapshot; }

    @Override
    public String toString() {
        return "SyncResult{success=" + success
                + ", message='" + statusMessage + '\''
                + ", daily=" + dailySalesTotal
                + ", prices=" + (priceUpdates == null ? 0 : priceUpdates.size())
                + ", stock=" + (stockSnapshot == null ? 0 : stockSnapshot.size())
                + '}';
    }
}
