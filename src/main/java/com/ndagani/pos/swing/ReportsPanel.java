package com.ndagani.pos.swing;

import com.ndagani.pos.dao.SaleDao;
import com.ndagani.pos.util.BusinessTime;
import com.ndagani.pos.viewmodel.SalesByPaymentRow;
import com.ndagani.pos.viewmodel.SalesByProductRow;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Back-office reports panel: daily sales total, sales by product, and sales
 * by payment type, for a chosen day.
 *
 * @author Ndagani Agrovet Development Team
 */
class ReportsPanel extends JPanel {

    private final SaleDao saleDao = new SaleDao();
    private final JTextField dateField = new JTextField(BusinessTime.today().toString(), 12);
    private final JLabel dailyLabel = new JLabel(" ");
    private final DefaultTableModel productModel = new DefaultTableModel(
            new Object[]{"Product", "SKU", "Qty Sold", "Revenue (KSh)"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final DefaultTableModel paymentModel = new DefaultTableModel(
            new Object[]{"Payment Type", "Sales", "Total (KSh)"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };

    ReportsPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> load());
        JLabel lbl = new JLabel("Date (yyyy-MM-dd):");
        JPanel toolbar = new JPanel();
        toolbar.setLayout(new BoxLayout(toolbar, BoxLayout.X_AXIS));
        toolbar.add(lbl); toolbar.add(BoxUtils.hgap(6)); toolbar.add(dateField);
        toolbar.add(BoxUtils.hgap(8)); toolbar.add(refresh);

        JPanel top = new JPanel(new BorderLayout());
        top.add(toolbar, BorderLayout.NORTH);
        dailyLabel.setFont(dailyLabel.getFont().deriveFont(14f));
        dailyLabel.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        top.add(dailyLabel, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);

        JTable productTable = new JTable(productModel);
        JTable paymentTable = new JTable(paymentModel);
        JPanel tables = new JPanel(new GridLayout(2, 1, 8, 8));
        JPanel p1 = titled("Sales by Product", productTable);
        JPanel p2 = titled("Sales by Payment Type", paymentTable);
        tables.add(p1);
        tables.add(p2);
        add(tables, BorderLayout.CENTER);
        load();
    }

    private JPanel titled(String title, JTable table) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createTitledBorder(title));
        p.add(new JScrollPane(table), BorderLayout.CENTER);
        return p;
    }

    void load() {
        LocalDate day;
        try {
            day = LocalDate.parse(dateField.getText().trim());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Enter the date as yyyy-MM-dd.");
            return;
        }
        final LocalDate d = day;
        Thread t = new Thread(() -> {
            try {
                BigDecimal[] summary = saleDao.dailySummary(d);
                List<SalesByProductRow> byProd = saleDao.salesByProduct(d, d);
                List<SalesByPaymentRow> byPay = saleDao.salesByPaymentType(d, d);
                SwingUtilities.invokeLater(() -> {
                    dailyLabel.setText(String.format(
                        "Daily sales for %s :  %s sales,  total KSh %s",
                        d.format(DateTimeFormatter.ISO_DATE),
                        summary[0].toPlainString(),
                        summary[1].toPlainString()));
                    productModel.setRowCount(0);
                    for (SalesByProductRow r : byProd) {
                        productModel.addRow(new Object[]{
                            r.getProductName(), r.getSku(),
                            r.getQuantitySold(), r.getRevenue().toPlainString()});
                    }
                    if (byProd.isEmpty()) productModel.addRow(new Object[]{"(no sales)", "", 0, "0.00"});
                    paymentModel.setRowCount(0);
                    for (SalesByPaymentRow r : byPay) {
                        paymentModel.addRow(new Object[]{
                            r.getPaymentType(), r.getSaleCount(), r.getTotal().toPlainString()});
                    }
                    if (byPay.isEmpty()) paymentModel.addRow(new Object[]{"(no sales)", 0, "0.00"});
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() ->
                    JOptionPane.showMessageDialog(this, "Report failed: " + e.getMessage()));
            }
        }, "reports-load");
        t.setDaemon(true);
        t.start();
    }
}
