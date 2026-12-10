package com.ndagani.pos.swing;

import com.ndagani.pos.dao.ProductDao;
import com.ndagani.pos.dao.SyncLogDao;
import com.ndagani.pos.model.Product;
import com.ndagani.pos.model.SyncLog;
import com.ndagani.pos.model.SyncResult;
import com.ndagani.pos.rmi.HeadOfficeService;
import com.ndagani.pos.rmi.client.RmiClient;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Back-office synchronisation panel.
 *
 * <p>Calls the RMI head-office service to publish price updates and to pull
 * back the daily sales total, current prices and a stock snapshot. Shows the
 * {@link SyncResult} status and lists the recent {@code sync_log} rows that
 * the service writes for every call.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
class SyncPanel extends JPanel {

    private final ProductDao productDao = new ProductDao();
    private final SyncLogDao syncLogDao = new SyncLogDao();
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JComboBox<Product> productCombo = new JComboBox<>();
    private final JTextField priceField = new JTextField(10);
    private final JLabel statusLabel = new JLabel(" ");
    private final JTextArea resultArea = new JTextArea(6, 40);
    private final DefaultTableModel logModel = new DefaultTableModel(
            new Object[]{"Time", "Client", "Direction", "Status", "Summary"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };

    SyncPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // ---- publish-price row ----
        JButton publish = new JButton("Publish Price");
        publish.addActionListener(e -> publishPrice());
        JButton syncNow = new JButton("Synchronize Now");
        syncNow.addActionListener(e -> synchronize());
        JButton refreshLog = new JButton("Refresh Log");
        refreshLog.addActionListener(e -> loadLog());

        JPanel priceRow = new JPanel();
        priceRow.setLayout(new BoxLayout(priceRow, BoxLayout.X_AXIS));
        priceRow.add(new JLabel("Product:"));
        priceRow.add(BoxUtils.hgap(6));
        priceRow.add(productCombo);
        priceRow.add(BoxUtils.hgap(8));
        priceRow.add(new JLabel("New price (KSh):"));
        priceRow.add(BoxUtils.hgap(6));
        priceRow.add(priceField);
        priceRow.add(BoxUtils.hgap(8));
        priceRow.add(publish);

        JPanel buttonRow = new JPanel();
        buttonRow.setLayout(new BoxLayout(buttonRow, BoxLayout.X_AXIS));
        buttonRow.add(syncNow);
        buttonRow.add(BoxUtils.hgap(8));
        buttonRow.add(refreshLog);

        statusLabel.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
        resultArea.setEditable(false);
        resultArea.setBorder(BorderFactory.createTitledBorder("Last synchronisation result"));

        JPanel top = new JPanel(new BorderLayout());
        JPanel topRows = new JPanel();
        topRows.setLayout(new BoxLayout(topRows, BoxLayout.Y_AXIS));
        topRows.add(priceRow);
        topRows.add(BoxUtils.vgap(6));
        topRows.add(buttonRow);
        topRows.add(statusLabel);
        top.add(topRows, BorderLayout.NORTH);
        top.add(new JScrollPane(resultArea), BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);

        JTable logTable = new JTable(logModel);
        JPanel logPanel = new JPanel(new BorderLayout());
        logPanel.setBorder(BorderFactory.createTitledBorder("Synchronisation log"));
        logPanel.add(new JScrollPane(logTable), BorderLayout.CENTER);
        add(logPanel, BorderLayout.CENTER);

        loadProducts();
        loadLog();
    }

    private void loadProducts() {
        Thread t = new Thread(() -> {
            try {
                List<Product> products = productDao.findAll();
                SwingUtilities.invokeLater(() -> {
                    DefaultComboBoxModel<Product> m = new DefaultComboBoxModel<>();
                    products.forEach(m::addElement);
                    productCombo.setModel(m);
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() ->
                    statusLabel.setText("Load products failed: " + e.getMessage()));
            }
        }, "sync-products");
        t.setDaemon(true);
        t.start();
    }

    private void publishPrice() {
        Product p = (Product) productCombo.getSelectedItem();
        if (p == null) { JOptionPane.showMessageDialog(this, "Pick a product."); return; }
        BigDecimal price;
        try { price = new BigDecimal(priceField.getText().trim()); }
        catch (Exception ex) { JOptionPane.showMessageDialog(this, "Enter a valid price."); return; }
        statusLabel.setText("Publishing price for " + p.getName() + "...");
        Thread t = new Thread(() -> {
            try {
                HeadOfficeService svc = RmiClient.lookup();
                boolean ok = svc.publishPrice(p.getId(), price);
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText(ok
                        ? "Published " + p.getName() + " -> KSh " + price.toPlainString()
                        : "Publish failed: product not found.");
                    loadLog();
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() ->
                    statusLabel.setText("Publish failed: " + e.getMessage()
                        + " (start the RMI server first)"));
            }
        }, "publish-price");
        t.setDaemon(true);
        t.start();
    }

    private void synchronize() {
        statusLabel.setText("Synchronising with head office...");
        Thread t = new Thread(() -> {
            try {
                HeadOfficeService svc = RmiClient.lookup();
                Map<Integer, BigDecimal> pushes = Map.of();   // pull-only by default
                SyncResult result = svc.synchronize("SWING-BACKOFFICE", pushes);
                SwingUtilities.invokeLater(() -> {
                    resultArea.setText(formatResult(result));
                    statusLabel.setText(result.isSuccess()
                        ? "Synchronisation succeeded."
                        : "Synchronisation reported a problem.");
                    loadLog();
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    resultArea.setText("");
                    statusLabel.setText("Synchronisation failed: " + e.getMessage()
                        + "\nStart the RMI server: mvn exec:java "
                        + "-Dexec.mainClass=com.ndagani.pos.rmi.server.RmiServerMain");
                });
            }
        }, "sync");
        t.setDaemon(true);
        t.start();
    }

    private String formatResult(SyncResult r) {
        StringBuilder sb = new StringBuilder();
        sb.append("Status:    ").append(r.isSuccess() ? "SUCCESS" : "FAILED").append('\n');
        sb.append("Server:    ").append(r.getServerTimestamp()).append('\n');
        sb.append("Message:   ").append(r.getStatusMessage()).append('\n');
        sb.append("Daily total: KSh ").append(
            r.getDailySalesTotal() == null ? "0" : r.getDailySalesTotal().toPlainString()).append('\n');
        sb.append("Prices returned: ").append(
            r.getPriceUpdates() == null ? 0 : r.getPriceUpdates().size()).append('\n');
        sb.append("Stock rows:      ").append(
            r.getStockSnapshot() == null ? 0 : r.getStockSnapshot().size());
        return sb.toString();
    }

    private void loadLog() {
        Thread t = new Thread(() -> {
            try {
                List<SyncLog> logs = syncLogDao.findRecent(50);
                SwingUtilities.invokeLater(() -> {
                    logModel.setRowCount(0);
                    for (SyncLog l : logs) {
                        logModel.addRow(new Object[]{
                            l.getSyncedAt() == null ? "" : l.getSyncedAt().format(FMT),
                            l.getClient(), l.getDirection(), l.getStatus(), l.getSummary()});
                    }
                    if (logs.isEmpty()) logModel.addRow(
                        new Object[]{"", "", "", "", "(no synchronisations yet)"});
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() ->
                    statusLabel.setText("Load log failed: " + e.getMessage()));
            }
        }, "sync-log");
        t.setDaemon(true);
        t.start();
    }

    /** Unused but kept so callers can refresh both products and log at once. */
    void reload() { loadProducts(); loadLog(); }
}
