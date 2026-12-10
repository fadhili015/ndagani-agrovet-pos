package com.ndagani.pos.swing;

import com.ndagani.pos.dao.StockDao;
import com.ndagani.pos.viewmodel.StockViewRow;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Back-office panel for viewing and updating stock levels.
 *
 * @author Ndagani Agrovet Development Team
 */
class StockPanel extends JPanel {

    private final StockDao stockDao = new StockDao();
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID", "Product", "Category", "On Hand", "Reorder", "Last Updated", "Last Counted"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private List<StockViewRow> rows = List.of();

    StockPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JButton refresh = new JButton("Refresh");
        JButton setCount = new JButton("Set Physical Count...");
        refresh.addActionListener(e -> load());
        setCount.addActionListener(e -> setPhysicalCount());
        JPanel toolbar = new JPanel();
        toolbar.setLayout(new BoxLayout(toolbar, BoxLayout.X_AXIS));
        toolbar.add(refresh); toolbar.add(BoxUtils.hgap(8)); toolbar.add(setCount);

        add(toolbar, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        load();
    }

    void load() {
        Thread t = new Thread(() -> {
            try {
                List<StockViewRow> list = stockDao.findAllWithProduct();
                SwingUtilities.invokeLater(() -> {
                    rows = list;
                    model.setRowCount(0);
                    for (StockViewRow r : list) {
                        model.addRow(new Object[]{
                            r.getProductId(), r.getProductName(), r.getCategory(),
                            r.getQuantityOnHand(), r.getReorderLevel(),
                            r.getLastUpdatedAt() == null ? "" : r.getLastUpdatedAt().format(FMT),
                            r.getLastCountedAt() == null ? "" : r.getLastCountedAt().format(FMT)});
                    }
                    // colour low-stock rows
                    table.setDefaultRenderer(Object.class, new LowStockRenderer(rows));
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() ->
                    JOptionPane.showMessageDialog(this, "Load failed: " + e.getMessage()));
            }
        }, "stock-load");
        t.setDaemon(true);
        t.start();
    }

    private void setPhysicalCount() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Select a product row first.");
            return;
        }
        StockViewRow sel = rows.get(table.convertRowIndexToModel(viewRow));
        JTextField qty = new JTextField(String.valueOf(sel.getQuantityOnHand()));
        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(BoxUtils.row("New physical count for " + sel.getProductName() + ":", qty));
        int ok = JOptionPane.showConfirmDialog(this, form, "Set Physical Count",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        try {
            int newQty = Integer.parseInt(qty.getText().trim());
            if (newQty < 0) throw new IllegalArgumentException("Quantity cannot be negative.");
            stockDao.setPhysicalCount(sel.getProductId(), newQty);
            load();
            JOptionPane.showMessageDialog(this,
                "Updated " + sel.getProductName() + " to " + newQty + " on hand.");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Update failed: " + ex.getMessage());
        }
    }

    /** Refreshes the row list used by the low-stock renderer after a reload. */
    private static final class LowStockRenderer extends javax.swing.table.DefaultTableCellRenderer {
        private final List<StockViewRow> rows;
        LowStockRenderer(List<StockViewRow> rows) { this.rows = rows; }
        @Override
        public java.awt.Component getTableCellRendererComponent(JTable t, Object v,
                boolean sel, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, v, sel, focus, row, col);
            int modelRow = t.convertRowIndexToModel(row);
            if (modelRow >= 0 && modelRow < rows.size() && rows.get(modelRow).isLow()) {
                setForeground(sel ? java.awt.Color.WHITE : new java.awt.Color(0xc0, 0x39, 0x2b));
            } else if (!sel) {
                setForeground(java.awt.Color.BLACK);
            }
            return this;
        }
    }
}
