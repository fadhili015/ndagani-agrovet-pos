package com.ndagani.pos.swing;

import com.ndagani.pos.model.User;
import com.ndagani.pos.rmi.client.RmiClient;
import com.ndagani.pos.util.DatabaseConnection;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Administrator-only Swing back-office application.
 *
 * <p>Entry point for Task Five. On start-up it shows
 * {@link AdminLoginDialog}; only an {@code ADMIN} user may proceed
 * (cashiers and supervisors are rejected). The main window presents the
 * five required menus or functions:</p>
 * <ul>
 *   <li><b>Products</b> - add and edit catalogue products ({@link ProductPanel});</li>
 *   <li><b>Stock</b> - view and update stock levels ({@link StockPanel});</li>
 *   <li><b>Reports</b> - daily sales total, sales by product, sales by payment
 *       type ({@link ReportsPanel});</li>
 *   <li><b>Synchronization</b> - publish prices and synchronise with the RMI
 *       head-office service ({@link SyncPanel});</li>
 *   <li><b>Exit</b> - close the application.</li>
 * </ul>
 *
 * <p>Run with:</p>
 * <pre>
 *   mvn exec:java -Dexec.mainClass=com.ndagani.pos.swing.BackOfficeApp
 * </pre>
 *
 * @author Ndagani Agrovet Development Team
 */
public class BackOfficeApp {

    static final String CARD_PRODUCTS = "Products";
    static final String CARD_STOCK    = "Stock";
    static final String CARD_REPORTS  = "Reports";
    static final String CARD_SYNC     = "Synchronization";

    private JFrame frame;
    private CardLayout cards;
    private JPanel cardPanel;
    private ProductPanel productPanel;
    private StockPanel stockPanel;
    private ReportsPanel reportsPanel;
    private SyncPanel syncPanel;
    private JLabel statusLabel;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // fall back to the default L&amp;F
            }
            new BackOfficeApp().run();
        });
    }

    private void run() {
        frame = new JFrame("Ndagani Agrovet - Back Office (Administrator)");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1000, 680);
        frame.setLocationRelativeTo(null);

        // Admin login guard. Blocks until an ADMIN logs in or cancels.
        User admin = AdminLoginDialog.requireAdmin(frame);
        if (admin == null) {
            System.exit(0);
            return;
        }

        buildPanels();
        buildMenu(admin);
        buildStatus();

        frame.setVisible(true);
        statusLabel.setText("Logged in: " + admin.getFullName()
            + " (ADMIN)   |   " + DatabaseConnection.ping()
            + "   |   " + RmiClient.tryPing());
        show(CARD_PRODUCTS);
    }

    private void buildPanels() {
        cards = new CardLayout();
        cardPanel = new JPanel(cards);
        cardPanel.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        productPanel = new ProductPanel();
        stockPanel = new StockPanel();
        reportsPanel = new ReportsPanel();
        syncPanel = new SyncPanel();
        cardPanel.add(productPanel, CARD_PRODUCTS);
        cardPanel.add(stockPanel, CARD_STOCK);
        cardPanel.add(reportsPanel, CARD_REPORTS);
        cardPanel.add(syncPanel, CARD_SYNC);
        frame.add(cardPanel, BorderLayout.CENTER);
    }

    private void buildMenu(User admin) {
        JMenuBar bar = new JMenuBar();

        bar.add(menu(CARD_PRODUCTS, "Manage the product catalogue.", () -> show(CARD_PRODUCTS)));
        bar.add(menu(CARD_STOCK, "View and update stock levels.", () -> show(CARD_STOCK)));
        bar.add(menu(CARD_REPORTS, "Daily sales, by product, by payment type.", () -> show(CARD_REPORTS)));
        bar.add(menu(CARD_SYNC, "Synchronise with the head-office RMI service.", () -> show(CARD_SYNC)));

        JMenu exitMenu = new JMenu("Exit");
        JMenuItem exitItem = new JMenuItem("Exit Back Office");
        exitItem.addActionListener(e -> confirmExit());
        exitMenu.add(exitItem);
        bar.add(exitMenu);

        JMenu helpMenu = new JMenu("Help");
        JMenuItem about = new JMenuItem("About");
        about.addActionListener(e -> JOptionPane.showMessageDialog(frame,
            "Ndagani Agrovet POS\n"
          + "JavaFX POS + Swing back office + RMI service.\n\n"
          + "Logged in: " + admin.getFullName() + " (ADMIN)\n"
          + "Database: ndagani_pos",
          "About", JOptionPane.INFORMATION_MESSAGE));
        helpMenu.add(about);
        bar.add(helpMenu);

        frame.setJMenuBar(bar);
    }

    private JMenu menu(String name, String tip, Runnable action) {
        JMenu m = new JMenu(name);
        m.setToolTipText(tip);
        JMenuItem open = new JMenuItem("Open " + name);
        open.addActionListener(e -> action.run());
        m.add(open);
        return m;
    }

    private void buildStatus() {
        statusLabel = new JLabel(" ");
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        JPanel south = new JPanel(new BorderLayout());
        south.add(statusLabel, BorderLayout.CENTER);
        frame.add(south, BorderLayout.SOUTH);
    }

    private void show(String card) {
        cards.show(cardPanel, card);
        // refresh the visible panel's data
        switch (card) {
            case CARD_PRODUCTS -> productPanel.load();
            case CARD_STOCK    -> stockPanel.load();
            case CARD_REPORTS  -> reportsPanel.load();
            case CARD_SYNC     -> syncPanel.reload();
        }
    }

    private void confirmExit() {
        int rc = JOptionPane.showConfirmDialog(frame, "Exit the back office?",
            "Exit", JOptionPane.OK_CANCEL_OPTION);
        if (rc == JOptionPane.OK_OPTION) {
            System.exit(0);
        }
    }
}
