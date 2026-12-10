package com.ndagani.pos.javafx;

import com.ndagani.pos.dao.StockDao;
import com.ndagani.pos.model.User;
import com.ndagani.pos.viewmodel.StockViewRow;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * The supervisor-only stock screen.
 *
 * <p>Lists every product's on-hand quantity, highlights rows at or below
 * the reorder level, and lets the supervisor set the physical count after a
 * manual shelf count (the "synchronise stock" action). Reachable only from
 * {@link PosView} when the logged-in user is a {@code SUPERVISOR}.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class StockView {

    private final User user;
    private final PosApp app;
    private final StockDao stockDao = new StockDao();

    private final ObservableList<StockViewRow> rows = FXCollections.observableArrayList();
    private final FilteredList<StockViewRow> filtered = new FilteredList<>(rows);
    private final TableView<StockViewRow> table = new TableView<>(filtered);
    private final TextField countField = new TextField();
    private final Label statusLabel = new Label();
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final BorderPane root;

    public StockView(User user, PosApp app) {
        this.user = user;
        this.app = app;
        root = new BorderPane();
        root.setTop(buildToolbar());
        root.setCenter(buildTable());
        root.setBottom(buildBottom());
        load();
    }

    public BorderPane getRoot() {
        return root;
    }

    private HBox buildToolbar() {
        Label title = new Label("Stock Levels - Ndagani Market");
        title.getStyleClass().add("brand");
        Label who = new Label(user.getFullName() + "  (SUPERVISOR)");
        who.getStyleClass().add("who");

        Button back = new Button("Back to POS");
        back.setOnAction(e -> app.backToPos());
        Button refresh = new Button("Refresh");
        refresh.setOnAction(e -> load());
        Button logout = new Button("Logout");
        logout.setOnAction(e -> app.showLogin());

        HBox bar = new HBox(10, title, who, back, refresh, logout);
        bar.setPadding(new Insets(10));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("toolbar");
        return bar;
    }

    private TableView<StockViewRow> buildTable() {
        table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        table.setPlaceholder(new Label("No stock data."));

        TableColumn<StockViewRow, Integer> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(new PropertyValueFactory<>("productId"));
        idCol.setPrefWidth(50);
        TableColumn<StockViewRow, String> nameCol = new TableColumn<>("Product");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("productName"));
        nameCol.setPrefWidth(220);
        TableColumn<StockViewRow, String> skuCol = new TableColumn<>("SKU");
        skuCol.setCellValueFactory(new PropertyValueFactory<>("sku"));
        skuCol.setPrefWidth(110);
        TableColumn<StockViewRow, String> catCol = new TableColumn<>("Category");
        catCol.setCellValueFactory(new PropertyValueFactory<>("category"));
        catCol.setPrefWidth(120);
        TableColumn<StockViewRow, Integer> qtyCol = new TableColumn<>("On Hand");
        qtyCol.setCellValueFactory(new PropertyValueFactory<>("quantityOnHand"));
        qtyCol.setPrefWidth(80);
        qtyCol.setStyle("-fx-alignment: CENTER-RIGHT;");
        TableColumn<StockViewRow, Integer> reorderCol = new TableColumn<>("Reorder Lvl");
        reorderCol.setCellValueFactory(new PropertyValueFactory<>("reorderLevel"));
        reorderCol.setPrefWidth(80);
        reorderCol.setStyle("-fx-alignment: CENTER-RIGHT;");
        TableColumn<StockViewRow, String> updCol = new TableColumn<>("Last Updated");
        updCol.setCellValueFactory(new PropertyValueFactory<>("lastUpdatedAt"));
        updCol.setPrefWidth(140);
        TableColumn<StockViewRow, String> cntCol = new TableColumn<>("Last Counted");
        cntCol.setCellValueFactory(new PropertyValueFactory<>("lastCountedAt"));
        cntCol.setPrefWidth(140);

        // highlight low-stock rows via a row factory + CSS class
        javafx.css.PseudoClass lowPc = javafx.css.PseudoClass.getPseudoClass("low");
        table.setRowFactory(tv -> new javafx.scene.control.TableRow<>() {
            @Override protected void updateItem(StockViewRow row, boolean empty) {
                super.updateItem(row, empty);
                pseudoClassStateChanged(lowPc, !empty && row != null && row.isLow());
            }
        });

        table.getColumns().setAll(List.of(idCol, nameCol, skuCol, catCol, qtyCol, reorderCol, updCol, cntCol));
        VBox wrap = new VBox(table);
        wrap.setPadding(new Insets(10));
        VBox.setVgrow(table, javafx.scene.layout.Priority.ALWAYS);
        root.setCenter(wrap);
        return table;
    }

    private VBox buildBottom() {
        CheckBox lowOnly = new CheckBox("Show low-stock only");
        lowOnly.selectedProperty().addListener((o, p, n) ->
            filtered.setPredicate(row -> !n || row.isLow()));

        countField.setPromptText("New physical count");
        countField.setPrefWidth(140);
        Button setCount = new Button("Update physical count");
        setCount.setOnAction(e -> updateCount());

        HBox row = new HBox(10, lowOnly, countField, setCount);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10));

        statusLabel.getStyleClass().add("status");
        VBox box = new VBox(8, row, statusLabel);
        box.setPadding(new Insets(10));
        box.getStyleClass().add("statusbar");
        return box;
    }

    private void load() {
        statusLabel.setText("Loading stock...");
        Thread t = new Thread(() -> {
            try {
                List<StockViewRow> list = stockDao.findAllWithProduct();
                Platform.runLater(() -> {
                    rows.setAll(list);
                    long low = list.stream().filter(StockViewRow::isLow).count();
                    statusLabel.setText("Loaded " + list.size() + " products; "
                        + low + " at or below reorder level.");
                });
            } catch (Exception e) {
                Platform.runLater(() -> statusLabel.setText("Load failed: " + e.getMessage()));
            }
        }, "stock-loader");
        t.setDaemon(true);
        t.start();
    }

    private void updateCount() {
        StockViewRow sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) {
            alert(Alert.AlertType.WARNING, "Select a product row first.");
            return;
        }
        int qty;
        try {
            qty = Integer.parseInt(countField.getText().trim());
        } catch (NumberFormatException ex) {
            alert(Alert.AlertType.WARNING, "Enter a valid whole quantity.");
            return;
        }
        if (qty < 0) {
            alert(Alert.AlertType.WARNING, "Quantity cannot be negative.");
            return;
        }
        Thread t = new Thread(() -> {
            try {
                stockDao.setPhysicalCount(sel.getProductId(), qty);
                Platform.runLater(() -> {
                    countField.clear();
                    load();
                    new Alert(Alert.AlertType.INFORMATION,
                        "Updated " + sel.getProductName() + " to " + qty + " on hand.",
                        ButtonType.OK).showAndWait();
                });
            } catch (Exception e) {
                Platform.runLater(() -> alert(Alert.AlertType.ERROR, "Update failed: " + e.getMessage()));
            }
        }, "stock-update");
        t.setDaemon(true);
        t.start();
    }

    private void alert(Alert.AlertType type, String msg) {
        Alert a = new Alert(type, msg, ButtonType.OK);
        a.setHeaderText(null);
        a.showAndWait();
    }
}
