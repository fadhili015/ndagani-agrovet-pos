package com.ndagani.pos.swing;

import com.ndagani.pos.dao.CategoryDao;
import com.ndagani.pos.dao.ProductDao;
import com.ndagani.pos.model.Category;
import com.ndagani.pos.model.Product;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.util.List;

/**
 * Back-office panel for managing the product catalogue: list, add and edit.
 *
 * @author Ndagani Agrovet Development Team
 */
class ProductPanel extends JPanel {

    private final ProductDao productDao = new ProductDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID", "Name", "Category", "SKU", "Unit Price", "Unit"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private List<Category> categories = List.of();
    private List<Product> rows = List.of();

    ProductPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JButton refresh = new JButton("Refresh");
        JButton add = new JButton("Add Product");
        JButton edit = new JButton("Edit Selected");
        refresh.addActionListener(e -> load());
        add.addActionListener(e -> openEditor(null));
        edit.addActionListener(e -> {
            int r = table.getSelectedRow();
            if (r < 0) { JOptionPane.showMessageDialog(this, "Select a product first."); return; }
            openEditor(rows.get(table.convertRowIndexToModel(r)));
        });
        JPanel toolbar = new JPanel();
        toolbar.setLayout(new BoxLayout(toolbar, BoxLayout.X_AXIS));
        toolbar.add(refresh); toolbar.add(BoxUtils.hgap(8));
        toolbar.add(add); toolbar.add(BoxUtils.hgap(8));
        toolbar.add(edit);

        add(toolbar, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        load();
    }

    void load() {
        Thread t = new Thread(() -> {
            try {
                List<Product> ps = productDao.findAll();
                List<Category> loadedCategories = categoryDao.findAll();
                SwingUtilities.invokeLater(() -> {
                    categories = loadedCategories;
                    rows = ps;
                    model.setRowCount(0);
                    for (Product p : ps) {
                        model.addRow(new Object[]{
                            p.getId(), p.getName(), categoryName(p.getCategoryId()), p.getSku(),
                            p.getUnitPrice().toPlainString(), p.getUnit()});
                    }
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() ->
                    JOptionPane.showMessageDialog(this, "Load failed: " + e.getMessage()));
            }
        }, "product-load");
        t.setDaemon(true);
        t.start();
    }

    private void openEditor(Product existing) {
        try {
            categories = categoryDao.findAll();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Load categories: " + e);
            return;
        }
        if (categories.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Add a category before creating products.");
            return;
        }
        JTextField name = new JTextField(existing == null ? "" : existing.getName());
        JTextField sku = new JTextField(existing == null ? "" : existing.getSku());
        JTextField price = new JTextField(existing == null ? "" : existing.getUnitPrice().toPlainString());
        JTextField unit = new JTextField(existing == null ? "each" : existing.getUnit());
        DefaultComboBoxModel<Category> catModel = new DefaultComboBoxModel<>();
        categories.forEach(catModel::addElement);
        JComboBox<Category> cat = new JComboBox<>(catModel);
        if (existing != null) {
            cat.setSelectedItem(categories.stream()
                .filter(c -> c.getId() == existing.getCategoryId())
                .findFirst().orElse(categories.get(0)));
        }

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(BoxUtils.row("Name:", name));
        form.add(BoxUtils.row("Category:", cat));
        form.add(BoxUtils.row("SKU:", sku));
        form.add(BoxUtils.row("Unit Price (KSh):", price));
        form.add(BoxUtils.row("Unit:", unit));

        int ok = JOptionPane.showConfirmDialog(this, form,
            existing == null ? "Add Product" : "Edit Product",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;

        try {
            Product p = existing == null ? new Product() : existing;
            p.setName(name.getText().trim());
            p.setSku(sku.getText().trim());
            p.setUnitPrice(new BigDecimal(price.getText().trim()));
            p.setUnit(unit.getText().trim());
            Category chosen = (Category) cat.getSelectedItem();
            if (chosen == null) throw new IllegalArgumentException("Pick a category.");
            p.setCategoryId(chosen.getId());
            if (existing == null) productDao.insert(p);
            else productDao.update(p);
            load();
            JOptionPane.showMessageDialog(this, "Saved " + p.getName() + ".");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Save failed: " + ex.getMessage());
        }
    }

    /** Looks up a category name from the cached list (avoids N+1 queries). */
    private String categoryName(int categoryId) {
        for (Category c : categories) {
            if (c.getId() == categoryId) return c.getName();
        }
        return "?";
    }
}
