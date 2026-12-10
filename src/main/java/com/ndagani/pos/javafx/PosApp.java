package com.ndagani.pos.javafx;

import com.ndagani.pos.model.User;
import com.ndagani.pos.rmi.client.RmiClient;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;

/**
 * JavaFX entry point for the Ndagani Agrovet point-of-sale client.
 *
 * <p>Run with:</p>
 * <pre>
 *   mvn javafx:run
 * </pre>
 * <p>The application first shows the {@link LoginView}. On a successful
 * login it swaps to the {@link PosView}; a supervisor additionally gets a
 * "Stock" button that opens the {@link StockView}. Logging out returns to
 * the login screen. Only {@code CASHIER} and {@code SUPERVISOR} roles may
 * use this client - an {@code ADMIN} is told to use the Swing back office.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class PosApp extends Application {

    private Stage stage;
    private User loggedInUser;

    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;
        stage.setTitle("Ndagani Agrovet - Point of Sale");
        stage.setMinWidth(960);
        stage.setMinHeight(620);
        showLogin();
        stage.show();
    }

    /** Replaces the current scene with the login screen. */
    public void showLogin() {
        loggedInUser = null;
        LoginView login = new LoginView(this::onLoginSuccess);
        Scene scene = new Scene(login.getRoot(), 420, 320);
        scene.getStylesheets().add(PosApp.css());
        stage.setScene(scene);
    }

    /** Called by {@link LoginView} when authentication succeeds. */
    private void onLoginSuccess(User user) {
        this.loggedInUser = user;
        switch (user.getRole()) {
            case ADMIN -> {
                // The admin does not use the POS client; the Swing back office is admin-only.
                alert(Alert.AlertType.INFORMATION,
                      "Administrator login",
                      "Administrators use the Swing back-office application.\n"
                    + "Please run:  mvn exec:java "
                    + "-Dexec.mainClass=com.ndagani.pos.swing.BackOfficeApp");
                showLogin();
            }
            case CASHIER, SUPERVISOR -> showPos();
            default -> showLogin();
        }
    }

    /** Replaces the current scene with the POS screen for the logged-in user. */
    public void showPos() {
        PosView pos = new PosView(loggedInUser, this);
        Scene scene = new Scene(pos.getRoot(), 1180, 700);
        scene.getStylesheets().add(PosApp.css());
        stage.setScene(scene);
    }

    /** Opens the supervisor-only stock screen as a new scene. */
    public void showStock() {
        StockView stock = new StockView(loggedInUser, this);
        Scene scene = new Scene(stock.getRoot(), 980, 600);
        scene.getStylesheets().add(PosApp.css());
        stage.setScene(scene);
    }

    /** Returns to the POS screen (from the stock screen). */
    public void backToPos() {
        showPos();
    }

    /** @return the RMI server status line, fetched off the FX thread. */
    public static String rmiStatus() {
        return RmiClient.tryPing();
    }

    /** URL of the bundled CSS, guarded so a missing file never breaks start-up. */
    static String css() {
        try {
            return PosApp.class.getResource("/pos.css").toExternalForm();
        } catch (Exception e) {
            return null;
        }
    }

    private void alert(Alert.AlertType type, String title, String msg) {
        Alert a = new Alert(type, msg);
        a.setTitle(title);
        a.setHeaderText(null);
        a.showAndWait();
    }

    @Override
    public void stop() {
        // Ensure the JVM exits when the window closes (RMI poller uses daemon threads).
        Platform.exit();
        System.exit(0);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
