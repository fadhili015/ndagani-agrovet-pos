package com.ndagani.pos.swing;

import com.ndagani.pos.dao.UserDao;
import com.ndagani.pos.model.User;
import com.ndagani.pos.model.UserRole;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.Dimension;
import java.awt.Frame;

/**
 * Modal login dialog for the Swing back-office application.
 *
 * <p>Authenticates the username + password against the {@code users} table
 * and additionally rejects anyone whose role is not {@code ADMIN} - this is
 * the guard that "prevents non-administrators from opening the back-office
 * application". The dialog blocks until a valid administrator logs in or the
 * user cancels (in which case {@link #getAuthenticatedAdmin()} returns
 * {@code null} and the application exits).</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class AdminLoginDialog extends JDialog {

    private final JTextField usernameField = new JTextField(16);
    private final JPasswordField passwordField = new JPasswordField(16);
    private final JLabel messageLabel = new JLabel(" ");
    private final UserDao userDao = new UserDao();
    private User authenticatedAdmin;

    public AdminLoginDialog(Frame owner) {
        super(owner, "Ndagani Agrovet - Back Office Login", true);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        build();
        pack();
        setLocationRelativeTo(owner);
    }

    private void build() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));

        JLabel title = new JLabel("Ndagani Agrovet - Back Office");
        title.setAlignmentX(LEFT_ALIGNMENT);
        title.setFont(title.getFont().deriveFont(16f));
        JLabel sub = new JLabel("Administrator access only");
        sub.setAlignmentX(LEFT_ALIGNMENT);
        panel.add(title);
        panel.add(sub);
        panel.add(Box.createVerticalStrut(14));

        panel.add(fieldRow("Username:", usernameField));
        panel.add(Box.createVerticalStrut(8));
        panel.add(fieldRow("Password:", passwordField));
        panel.add(Box.createVerticalStrut(12));

        messageLabel.setForeground(new java.awt.Color(0xc0, 0x39, 0x2b));
        messageLabel.setAlignmentX(LEFT_ALIGNMENT);
        panel.add(messageLabel);
        panel.add(Box.createVerticalStrut(12));

        JButton login = new JButton("Log in");
        JButton cancel = new JButton("Cancel");
        login.addActionListener(e -> attempt());
        cancel.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(login);

        JPanel buttons = new JPanel();
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        buttons.setAlignmentX(LEFT_ALIGNMENT);
        buttons.add(Box.createHorizontalGlue());
        buttons.add(login);
        buttons.add(Box.createHorizontalStrut(8));
        buttons.add(cancel);
        panel.add(buttons);

        setContentPane(panel);
        setPreferredSize(new Dimension(360, 230));
    }

    private JPanel fieldRow(String label, JTextField field) {
        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.setAlignmentX(LEFT_ALIGNMENT);
        JLabel l = new JLabel(label);
        l.setPreferredSize(new Dimension(90, l.getPreferredSize().height));
        row.add(l);
        row.add(field);
        return row;
    }

    private void attempt() {
        String u = usernameField.getText().trim();
        String p = new String(passwordField.getPassword());
        messageLabel.setText(" ");
        setBusy(true);
        Thread worker = new Thread(() -> {
            try {
                User user = userDao.authenticate(u, p);
                SwingUtilities.invokeLater(() -> {
                    setBusy(false);
                    if (user == null) {
                        messageLabel.setText("Invalid username or password.");
                        passwordField.setText("");
                    } else if (user.getRole() != UserRole.ADMIN) {
                        messageLabel.setText(
                            user.getRole() + " users cannot open the back office.");
                        passwordField.setText("");
                    } else {
                        authenticatedAdmin = user;
                        dispose();
                    }
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(false);
                    messageLabel.setText("Login failed: " + ex.getMessage());
                });
            }
        }, "admin-login");
        worker.setDaemon(true);
        worker.start();
    }

    private void setBusy(boolean busy) {
        usernameField.setEnabled(!busy);
        passwordField.setEnabled(!busy);
    }

    /** @return the authenticated administrator, or {@code null} if cancelled/failed */
    public User getAuthenticatedAdmin() {
        return authenticatedAdmin;
    }

    /** Convenience: shows the dialog and returns the admin or exits. */
    static User requireAdmin(Frame owner) {
        AdminLoginDialog d = new AdminLoginDialog(owner);
        d.setVisible(true);
        if (d.getAuthenticatedAdmin() == null) {
            JOptionPane.showMessageDialog(owner,
                "Back-office access requires an administrator login.",
                "Access denied", JOptionPane.WARNING_MESSAGE);
        }
        return d.getAuthenticatedAdmin();
    }
}
