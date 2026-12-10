package com.ndagani.pos.javafx;

import com.ndagani.pos.dao.CategoryDao;
import com.ndagani.pos.dao.ProductDao;
import com.ndagani.pos.dao.SaleDao;
import com.ndagani.pos.model.CartItem;
import com.ndagani.pos.model.Category;
import com.ndagani.pos.model.PaymentType;
import com.ndagani.pos.model.Sale;
import com.ndagani.pos.model.User;
import com.ndagani.pos.model.UserRole;
import com.ndagani.pos.viewmodel.ProductCatalogRow;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.print.PageLayout;
import javafx.print.PrinterJob;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.stage.Modality;
import javafx.util.converter.IntegerStringConverter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The point-of-sale screen: product grid, cart, checkout.
 *
 * <p>Shows product id, name, category, price, available stock and a
 * quantity field. The operator searches by name/SKU and filters by
 * category, adds products to a cart, edits or removes quantities, sees a
 * live cart total, and checks out with cash or M-Pesa. Stock is reduced
 * atomically inside {@link SaleDao#checkout}; sales that exceed available
 * stock are rejected before checkout, and any transaction failure rolls
 * back with a clear error and no receipt.</p>
 *
 * <p>Supervisors additionally see a "Stock" button that opens
 * {@link StockView}; cashiers do not. The {@link PricePoller} refreshes
 * prices from the RMI head-office service in the background.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class PosView {

    private final User user;
    private final PosApp app;
    private final ProductDao productDao = new ProductDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final SaleDao saleDao = new SaleDao();

    private final ObservableList<ProductCatalogRow> products = FXCollections.observableArrayList();
    private final ObservableList<CartItem> cart = FXCollections.observableArrayList();
    private final List<Category> categories = new ArrayList<>();

    private final TableView<ProductCatalogRow> productTable = new TableView<>();
    private final TableView<CartItem> cartTable = new TableView<>();
    private final TextField searchField = new TextField();
    private final ComboBox<String> categoryCombo = new ComboBox<>();
    private final TextField qtyField = new TextField("1");
    private final Label totalLabel = new Label("KSh 0.00");
    private final RadioButton cashRadio = new RadioButton("Cash");
    private final RadioButton mpesaRadio = new RadioButton("M-Pesa");
    private final TextField amountField = new TextField();
    private final TextField mpesaRefField = new TextField();
    private final Label statusLabel = new Label();
    private final Label priceSyncLabel = new Label();
    private PricePoller pricePoller;

    public PosView(User user, PosApp app) {
        this.user = user;
        this.app = app;
        BorderPane root = new BorderPane();
        root.setTop(buildToolbar());
        root.setCenter(buildCenter());
        root.setBottom(buildStatusBar());
        this.root = root;
        loadCatalog();
        startPricePoller();
    }

    private final BorderPane root;

    public BorderPane getRoot() {
        return root;
    }

    // ---- toolbar -------------------------------------------------------

    private HBox buildToolbar() {
        Label brand = new Label("Ndagani Agrovet - POS");
        brand.getStyleClass().add("brand");
        Label who = new Label(user.getFullName() + "  (" + user.getRole() + ")");
        who.getStyleClass().add("who");

        searchField.setPromptText("Search name or SKU...");
        searchField.setPrefWidth(220);
        searchField.textProperty().addListener((o, p, n) -> applyFilter());

        categoryCombo.getItems().add("All categories");
        categoryCombo.getSelectionModel().select(0);
        categoryCombo.getSelectionModel().selectedItemProperty()
                .addListener((o, p, n) -> applyFilter());

        Button refresh = new Button("Refresh");
        refresh.setOnAction(e -> loadCatalog());

        HBox toolbar = new HBox(10, brand, who, searchField, categoryCombo, refresh);
        toolbar.setPadding(new Insets(10));
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.getStyleClass().add("toolbar");

        if (user.getRole() == UserRole.SUPERVISOR) {
            Button stockBtn = new Button("Stock");
            stockBtn.getStyleClass().add("nav");
            stockBtn.setOnAction(e -> {
                stopPricePoller();
                app.showStock();
            });
            toolbar.getChildren().add(stockBtn);
        }
        Button logout = new Button("Logout");
        logout.getStyleClass().add("nav");
        logout.setOnAction(e -> {
            stopPricePoller();
            app.showLogin();
        });
        toolbar.getChildren().add(logout);
        HBox.setHgrow(brand, Priority.NEVER);
        return toolbar;
    }

    // ---- center: products + cart --------------------------------------

    private HBox buildCenter() {
        buildProductTable();
        VBox left = new VBox(6, productTable, buildAddBar());
        left.setPadding(new Insets(10));
        left.setPrefWidth(620);

        buildCartTable();
        VBox right = new VBox(6, new Label("Cart"), cartTable,
                buildTotalRow(), buildPaymentBox());
        right.setPadding(new Insets(10));
        right.setPrefWidth(420);
        HBox.setHgrow(right, Priority.ALWAYS);
        return new HBox(8, left, right);
    }

    private void buildProductTable() {
        productTable.setItems(products);
        productTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        productTable.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        productTable.setPlaceholder(new Label("No products."));

        TableColumn<ProductCatalogRow, Integer> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(new PropertyValueFactory<>("productId"));
        idCol.setPrefWidth(50);
        idCol.setStyle("-fx-alignment: CENTER;");

        TableColumn<ProductCatalogRow, String> nameCol = new TableColumn<>("Product");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("name"));
        nameCol.setPrefWidth(200);

        TableColumn<ProductCatalogRow, String> catCol = new TableColumn<>("Category");
        catCol.setCellValueFactory(new PropertyValueFactory<>("category"));
        catCol.setPrefWidth(110);

        TableColumn<ProductCatalogRow, BigDecimal> priceCol = new TableColumn<>("Price");
        priceCol.setCellValueFactory(new PropertyValueFactory<>("unitPrice"));
        priceCol.setPrefWidth(90);
        priceCol.setStyle("-fx-alignment: CENTER-RIGHT;");

        TableColumn<ProductCatalogRow, Integer> stockCol = new TableColumn<>("Stock");
        stockCol.setCellValueFactory(new PropertyValueFactory<>("quantityOnHand"));
        stockCol.setPrefWidth(70);
        stockCol.setStyle("-fx-alignment: CENTER-RIGHT;");
        stockCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Integer v, boolean empty) {
                super.updateItem(v, empty);
                setAlignment(Pos.CENTER_RIGHT);
                if (empty || v == null) { setText(null); setStyle(""); }
                else {
                    setText(String.valueOf(v));
                    int reorder = 5;
                    setStyle(v <= reorder ? "-fx-text-fill: #c0392b; -fx-font-weight: bold;"
                                          : "");
                }
            }
        });

        productTable.getColumns().setAll(List.of(idCol, nameCol, catCol, priceCol, stockCol));
    }

    private HBox buildAddBar() {
        Label qtyLabel = new Label("Qty:");
        qtyField.setPrefWidth(60);
        Button addBtn = new Button("Add to Cart");
        addBtn.setDefaultButton(true);
        addBtn.setOnAction(e -> addToCart());
        HBox bar = new HBox(8, qtyLabel, qtyField, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private void buildCartTable() {
        cartTable.setItems(cart);
        cartTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        cartTable.setPlaceholder(new Label("Cart is empty."));
        cartTable.setEditable(true);

        TableColumn<CartItem, String> nameCol = new TableColumn<>("Item");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("productName"));
        nameCol.setPrefWidth(180);

        TableColumn<CartItem, BigDecimal> priceCol = new TableColumn<>("Unit Price");
        priceCol.setCellValueFactory(new PropertyValueFactory<>("unitPrice"));
        priceCol.setPrefWidth(80);
        priceCol.setStyle("-fx-alignment: CENTER-RIGHT;");

        TableColumn<CartItem, Integer> qtyCol = new TableColumn<>("Qty");
        qtyCol.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        qtyCol.setPrefWidth(60);
        qtyCol.setStyle("-fx-alignment: CENTER;");
        qtyCol.setCellFactory(TextFieldTableCell.forTableColumn(new IntegerStringConverter()));
        qtyCol.setOnEditCommit(e -> {
            CartItem item = e.getRowValue();
            int newQty = e.getNewValue();
            int available = availableStock(item.getProductId());
            if (newQty <= 0) {
                warn("Quantity must be at least 1.");
                newQty = 1;
            } else if (newQty > available) {
                warn("Only " + available + " on hand for " + item.getProductName()
                   + "; quantity set to " + available + ".");
                newQty = available;
            }
            item.setQuantity(newQty);
            cartTable.refresh();
            refreshTotal();
        });

        TableColumn<CartItem, BigDecimal> lineCol = new TableColumn<>("Line Total");
        lineCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getLineTotal()));
        lineCol.setPrefWidth(90);
        lineCol.setStyle("-fx-alignment: CENTER-RIGHT;");

        cartTable.getColumns().setAll(List.of(nameCol, priceCol, qtyCol, lineCol));
    }

    private HBox buildTotalRow() {
        Label l = new Label("Total:");
        l.setStyle("-fx-font-weight: bold;");
        totalLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 16px;");
        HBox row = new HBox(10, l, totalLabel);
        row.setAlignment(Pos.CENTER_RIGHT);
        row.setPadding(new Insets(6, 0, 6, 0));
        return row;
    }

    private VBox buildPaymentBox() {
        ToggleGroup tg = new ToggleGroup();
        cashRadio.setToggleGroup(tg);
        mpesaRadio.setToggleGroup(tg);
        cashRadio.setSelected(true);
        cashRadio.selectedProperty().addListener((o, p, n) -> updatePaymentFields());
        mpesaRefField.setPromptText("M-Pesa transaction code");
        amountField.setPromptText("Amount paid (KSh)");
        updatePaymentFields();

        Button checkout = new Button("Checkout");
        checkout.getStyleClass().add("primary");
        checkout.setOnAction(e -> doCheckout());
        Button clear = new Button("Clear Cart");
        clear.setOnAction(e -> { cart.clear(); refreshTotal(); });

        HBox radios = new HBox(16, cashRadio, mpesaRadio);
        HBox buttons = new HBox(8, checkout, clear);
        VBox box = new VBox(8,
                new Label("Payment"), radios,
                labelled("Amount paid (KSh)", amountField),
                labelled("M-Pesa reference", mpesaRefField),
                buttons);
        box.setPadding(new Insets(8, 0, 0, 0));
        return box;
    }

    private VBox labelled(String text, TextField field) {
        VBox v = new VBox(3, new Label(text), field);
        field.setMaxWidth(Double.MAX_VALUE);
        VBox.setVgrow(field, Priority.ALWAYS);
        return v;
    }

    private void updatePaymentFields() {
        boolean mpesa = mpesaRadio.isSelected();
        mpesaRefField.setDisable(!mpesa);
        if (!mpesa) mpesaRefField.clear();
        amountField.setPromptText(mpesa ? "Must equal total (KSh)" : "Amount tendered (KSh)");
    }

    private HBox buildStatusBar() {
        priceSyncLabel.getStyleClass().add("status");
        statusLabel.getStyleClass().add("status");
        HBox bar = new HBox(20, priceSyncLabel, statusLabel);
        bar.setPadding(new Insets(6, 12, 6, 12));
        bar.getStyleClass().add("statusbar");
        return bar;
    }

    // ---- data loading / filtering -------------------------------------

    private void loadCatalog() {
        statusLabel.setText("Loading products...");
        Thread t = new Thread(() -> {
            try {
                List<ProductCatalogRow> rows = productDao.findAllCatalog();
                if (categories.isEmpty()) {
                    categories.addAll(categoryDao.findAll());
                    Platform.runLater(() -> {
                        categoryCombo.getItems().clear();
                        categoryCombo.getItems().add("All categories");
                        for (Category c : categories) categoryCombo.getItems().add(c.getName());
                        categoryCombo.getSelectionModel().select(0);
                    });
                }
                Platform.runLater(() -> {
                    rows.sort(Comparator.comparingInt(ProductCatalogRow::getProductId));
                    products.setAll(rows);
                    applyFilter();
                    statusLabel.setText("Loaded " + rows.size() + " products.");
                });
            } catch (Exception e) {
                Platform.runLater(() -> statusLabel.setText("Load failed: " + e.getMessage()));
            }
        }, "catalog-loader");
        t.setDaemon(true);
        t.start();
    }

    private void applyFilter() {
        String term = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();
        String cat = categoryCombo.getValue();
        List<ProductCatalogRow> filtered = new ArrayList<>();
        for (ProductCatalogRow r : products) {
            boolean matchesCat = cat == null || cat.startsWith("All") || cat.equals(r.getCategory());
            boolean matchesTerm = term.isEmpty()
                || r.getName().toLowerCase().contains(term)
                || r.getSku().toLowerCase().contains(term);
            if (matchesCat && matchesTerm) filtered.add(r);
        }
        // preserve full list but show filtered: use a separate observable for the table
        productTable.setItems(FXCollections.observableArrayList(filtered));
    }

    // ---- cart actions --------------------------------------------------

    private int availableStock(int productId) {
        for (ProductCatalogRow r : products) {
            if (r.getProductId() == productId) return r.getQuantityOnHand();
        }
        return 0;
    }

    private void addToCart() {
        ProductCatalogRow sel = productTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            warn("Select a product first.");
            return;
        }
        int qty;
        try {
            qty = Integer.parseInt(qtyField.getText().trim());
        } catch (NumberFormatException ex) {
            warn("Enter a valid whole quantity.");
            return;
        }
        if (qty <= 0) { warn("Quantity must be at least 1."); return; }
        int available = sel.getQuantityOnHand();
        if (qty > available) {
            warn("Only " + available + " " + sel.getUnit()
               + "(s) of " + sel.getName() + " available.");
            return;
        }
        // merge with an existing line for the same product
        for (CartItem existing : cart) {
            if (existing.getProductId() == sel.getProductId()) {
                int merged = existing.getQuantity() + qty;
                if (merged > available) {
                    warn("That would exceed available stock (" + available + ").");
                    return;
                }
                existing.setQuantity(merged);
                cartTable.refresh();
                refreshTotal();
                qtyField.setText("1");
                return;
            }
        }
        cart.add(sel.toCartItem(qty));
        refreshTotal();
        qtyField.setText("1");
    }

    private void refreshTotal() {
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem i : cart) total = total.add(i.getLineTotal());
        totalLabel.setText("KSh " + total.toPlainString());
    }

    // ---- checkout ------------------------------------------------------

    private void doCheckout() {
        if (cart.isEmpty()) { warn("The cart is empty."); return; }
        PaymentType type = mpesaRadio.isSelected() ? PaymentType.MPESA : PaymentType.CASH;
        BigDecimal amountPaid;
        try {
            amountPaid = new BigDecimal(amountField.getText().trim());
        } catch (Exception ex) {
            warn("Enter a valid amount paid.");
            return;
        }
        String mpesaRef = mpesaRefField.getText() == null ? "" : mpesaRefField.getText().trim();
        List<CartItem> snapshot = new ArrayList<>(cart);

        statusLabel.setText("Processing sale...");
        Thread worker = new Thread(() -> {
            try {
                Sale sale = saleDao.checkout(user.getId(), type, amountPaid, mpesaRef, snapshot);
                Platform.runLater(() -> {
                    cart.clear();
                    refreshTotal();
                    amountField.clear();
                    mpesaRefField.clear();
                    loadCatalog();              // refresh stock after the sale
                    showReceipt(sale, snapshot);
                    statusLabel.setText("Sale " + sale.getReceiptNo() + " completed.");
                });
            } catch (IllegalArgumentException ex) {
                Platform.runLater(() -> {
                    error("Cannot complete sale", ex.getMessage());
                    statusLabel.setText("Sale rejected.");
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    error("Transaction failed",
                          "The sale was rolled back. No receipt was generated.\n"
                        + "Reason: " + ex.getMessage());
                    statusLabel.setText("Transaction failed - rolled back.");
                });
            }
        }, "checkout-worker");
        worker.setDaemon(true);
        worker.start();
    }

    private void showReceipt(Sale sale, List<CartItem> items) {
        String receiptText = ReceiptFormatter.format(sale, items, user.getFullName());
        ButtonType printButton =
                new ButtonType("Print receipt", ButtonBar.ButtonData.OK_DONE);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Sale completed");
        dialog.setResizable(true);
        if (root.getScene() != null && root.getScene().getWindow() != null) {
            dialog.initOwner(root.getScene().getWindow());
            dialog.initModality(Modality.WINDOW_MODAL);
        }

        TextArea preview = new TextArea(receiptText);
        preview.setEditable(false);
        preview.setWrapText(false);
        preview.setPrefColumnCount(42);
        preview.setPrefRowCount(Math.max(12,
                Math.min(30, receiptText.split("\n", -1).length)));
        preview.setStyle("-fx-font-family: monospace; -fx-font-size: 13px;");

          Label heading = new Label("Receipt preview");
        heading.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        VBox content = new VBox(8, heading, preview);
        content.setPadding(new Insets(8));

        dialog.getDialogPane().getButtonTypes().addAll(printButton, ButtonType.CLOSE);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setPrefWidth(500);
        dialog.getDialogPane().lookupButton(printButton).getStyleClass().add("primary");

        dialog.showAndWait()
                .filter(printButton::equals)
                .ifPresent(button -> printReceipt(receiptText));
    }

    private void printReceipt(String receiptText) {
        PrinterJob job = null;
        try {
            job = PrinterJob.createPrinterJob();
            if (job == null) {
                error("Printer unavailable", "No printer is available.");
                return;
            }
            if (!job.showPrintDialog(root.getScene().getWindow())) {
                job.cancelJob();
                return;
            }

            PageLayout layout = job.getJobSettings().getPageLayout();
            Font font = Font.font("Monospaced", 9);
            Text lineMeasure = new Text("Ag");
            lineMeasure.setFont(font);
            double lineHeight = lineMeasure.getLayoutBounds().getHeight() + 2;
            int linesPerPage = Math.max(1,
                    (int) ((layout.getPrintableHeight() - lineHeight) / lineHeight));
            String[] lines = receiptText.split("\\R", -1);
            int lineCount = lines.length;
            if (lineCount > 0 && lines[lineCount - 1].isEmpty()) {
                lineCount--;
            }

            for (int start = 0; start < lineCount; start += linesPerPage) {
                int end = Math.min(lineCount, start + linesPerPage);
                StringBuilder pageText = new StringBuilder();
                for (int i = start; i < end; i++) {
                    if (i > start) {
                        pageText.append('\n');
                    }
                    pageText.append(lines[i]);
                }
                Text page = new Text(pageText.toString());
                page.setFont(font);
                page.setLineSpacing(2);
                page.setWrappingWidth(Math.min(270, layout.getPrintableWidth()));
                if (!job.printPage(page)) {
                    job.cancelJob();
                    error("Printing failed",
                            "The receipt could not be sent to the printer.");
                    return;
                }
            }
            if (!job.endJob()) {
                job.cancelJob();
                error("Printing failed", "The printer did not complete the receipt job.");
            }
        } catch (RuntimeException ex) {
            if (job != null) {
                job.cancelJob();
            }
            error("Printing failed", "The receipt could not be printed.\nReason: "
                    + ex.getMessage());
        }
    }

    // ---- price poller --------------------------------------------------

    private void startPricePoller() {
        pricePoller = new PricePoller(8,
            prices -> {
                // Refresh displayed prices from head office. Lines already in
                // the cart keep their captured CartItem.unitPrice, so an
                // in-flight sale is not retroactively repriced.
                for (ProductCatalogRow r : products) {
                    BigDecimal p = prices.get(r.getProductId());
                    if (p != null && p.compareTo(r.getUnitPrice()) != 0) {
                        r.setUnitPrice(p);
                    }
                }
                applyFilter();
                productTable.refresh();
            },
            msg -> priceSyncLabel.setText(msg));
        pricePoller.start();
    }

    private void stopPricePoller() {
        if (pricePoller != null) pricePoller.stop();
    }

    // ---- dialogs -------------------------------------------------------

    private void warn(String msg) {
        Alert a = new Alert(Alert.AlertType.WARNING, msg, ButtonType.OK);
        a.setHeaderText(null);
        a.showAndWait();
    }

    private void error(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR, msg, ButtonType.OK);
        a.setTitle(title);
        a.setHeaderText(null);
        a.showAndWait();
    }

    /** Restarts the price poller when returning to this view. */
    public void resumePoller() {
        startPricePoller();
    }
}
