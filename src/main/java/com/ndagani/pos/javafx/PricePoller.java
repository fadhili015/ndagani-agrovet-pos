package com.ndagani.pos.javafx;

import com.ndagani.pos.rmi.HeadOfficeService;
import com.ndagani.pos.rmi.client.RmiClient;

import javafx.application.Platform;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Polls the RMI head-office service for published price updates and delivers
 * them to the JavaFX POS client.
 *
 * <p>A daemon thread calls {@link HeadOfficeService#currentPrices()} every
 * {@link #intervalSeconds} seconds. When a price has changed since the last
 * poll, the change is handed to the supplied callback on the FX thread (via
 * {@link Platform#runLater}) so the product grid and any open cart refresh
 * safely. If the RMI server is unreachable the poller simply retries next
 * tick - it never crashes the UI.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class PricePoller {

    private final long intervalSeconds;
    private final java.util.function.Consumer<Map<Integer, BigDecimal>> onChange;
    private final java.util.function.Consumer<String> onStatus;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private Map<Integer, BigDecimal> lastPrices = Map.of();
    private Thread thread;

    /**
     * @param intervalSeconds how often to poll
     * @param onChange        called on the FX thread with the full price map
     *                        when at least one price has changed
     * @param onStatus        called on the FX thread with a status line
     *                        (e.g. "Price sync: 12 prices, 2 changed")
     */
    public PricePoller(long intervalSeconds,
                       java.util.function.Consumer<Map<Integer, BigDecimal>> onChange,
                       java.util.function.Consumer<String> onStatus) {
        this.intervalSeconds = intervalSeconds;
        this.onChange = onChange;
        this.onStatus = onStatus;
    }

    /** Starts the daemon polling thread (idempotent). */
    public void start() {
        if (running.compareAndSet(false, true)) {
            thread = new Thread(this::loop, "price-poller");
            thread.setDaemon(true);
            thread.start();
        }
    }

    /** Stops the polling thread. */
    public void stop() {
        running.set(false);
        if (thread != null) {
            thread.interrupt();
        }
    }

    private void loop() {
        while (running.get()) {
            try {
                HeadOfficeService svc = RmiClient.lookup();
                Map<Integer, BigDecimal> prices = svc.currentPrices();
                int changed = countChanged(prices);
                if (changed > 0) {
                    Platform.runLater(() -> onChange.accept(prices));
                }
                final int ch = changed;
                Platform.runLater(() -> onStatus.accept(
                    "Price sync OK: " + prices.size() + " prices, "
                    + ch + " updated."));
                lastPrices = prices;
            } catch (Exception e) {
                Platform.runLater(() -> onStatus.accept(
                    "Price sync off: " + e.getMessage()
                    + " (start the RMI server to enable live prices)"));
            }
            try {
                Thread.sleep(Math.max(2, intervalSeconds) * 1000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private int countChanged(Map<Integer, BigDecimal> prices) {
        int changed = 0;
        for (var e : prices.entrySet()) {
            BigDecimal prev = lastPrices.get(e.getKey());
            if (prev == null || prev.compareTo(e.getValue()) != 0) {
                changed++;
            }
        }
        return changed;
    }
}
