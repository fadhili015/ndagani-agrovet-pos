package com.ndagani.pos.javafx;

import com.ndagani.pos.dao.UserDao;
import com.ndagani.pos.model.User;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * The login screen for the JavaFX POS client.
 *
 * <p>Username + password fields authenticate against the {@code users}
 * table via {@link UserDao#authenticate}. Authentication runs off the FX
 * thread; the result is applied on the FX thread. A bad username or
 * password shows a clear invalid-login message and re-enables the form.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class LoginView {

    private final VBox root;
    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final Label messageLabel = new Label();
    private final Button loginButton = new Button("Log in");
    private final ProgressIndicator spinner = new ProgressIndicator();

    /**
     * @param onSuccess called on the FX thread with the authenticated user
     */
    public LoginView(java.util.function.Consumer<User> onSuccess) {
        usernameField.setPromptText("username");
        passwordField.setPromptText("password");
        messageLabel.getStyleClass().add("error");
        spinner.setMaxWidth(28);
        spinner.setMaxHeight(28);
        spinner.setVisible(false);

        loginButton.setDefaultButton(true);
        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setOnAction(e -> doLogin(onSuccess));

        Label title = new Label("Ndagani Agrovet");
        title.getStyleClass().add("title");
        Label subtitle = new Label("Point of Sale");
        subtitle.getStyleClass().add("subtitle");

        VBox form = new VBox(8,
                title, subtitle,
                labelled("Username", usernameField),
                labelled("Password", passwordField),
                loginButton,
                messageLabel,
                spinner);
        form.setAlignment(Pos.CENTER);
        form.setMaxWidth(320);
        form.setPadding(new Insets(24));
        form.getStyleClass().add("login-card");

        root = new VBox(form);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(40));
    }

    private Node labelled(String text, javafx.scene.control.Control field) {
        Label l = new Label(text);
        VBox v = new VBox(3, l, field);
        field.setMaxWidth(Double.MAX_VALUE);
        VBox.setVgrow(field, javafx.scene.layout.Priority.ALWAYS);
        return v;
    }

    private void doLogin(java.util.function.Consumer<User> onSuccess) {
        String u = usernameField.getText();
        String p = passwordField.getText();
        messageLabel.setText("");
        setBusy(true);
        UserDao dao = new UserDao();
        Thread worker = new Thread(() -> {
            try {
                User user = dao.authenticate(u, p);
                Platform.runLater(() -> {
                    setBusy(false);
                    if (user == null) {
                        messageLabel.setText(
                            "Invalid username or password. Try again.");
                        passwordField.clear();
                        usernameField.requestFocus();
                    } else {
                        onSuccess.accept(user);
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    setBusy(false);
                    messageLabel.setText("Login failed: " + ex.getMessage());
                });
            }
        }, "login-worker");
        worker.setDaemon(true);
        worker.start();
    }

    private void setBusy(boolean busy) {
        loginButton.setDisable(busy);
        usernameField.setDisable(busy);
        passwordField.setDisable(busy);
        spinner.setVisible(busy);
    }

    public VBox getRoot() {
        return root;
    }
}
