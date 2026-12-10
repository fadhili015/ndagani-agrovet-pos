package com.ndagani.pos.viewmodel;

import com.ndagani.pos.model.CartItem;

import java.math.BigDecimal;

/**
 * View-model row for the JavaFX POS product grid: one product joined with
 * its category name and its current on-hand stock.
 *
 * <p>Populated by
 * {@link com.ndagani.pos.dao.ProductDao#findAllCatalog()} so the grid loads
 * in a single query. The selected row is converted to a {@link CartItem} by
 * {@link #toCartItem(int)} when the cashier clicks "Add to cart".</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class ProductCatalogRow {

    private final int productId;
    private final String name;
    private final String sku;
    private final String category;
    private BigDecimal unitPrice;
    private final String unit;
    private int quantityOnHand;

    public ProductCatalogRow(int productId, String name, String sku, String category,
                              BigDecimal unitPrice, String unit, int quantityOnHand) {
        this.productId = productId;
        this.name = name;
        this.sku = sku;
        this.category = category;
        this.unitPrice = unitPrice;
        this.unit = unit;
        this.quantityOnHand = quantityOnHand;
    }

    public int getProductId() { return productId; }
    public String getName() { return name; }
    public String getSku() { return sku; }
    public String getCategory() { return category; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    /** Allows the RMI price poller to refresh the displayed price in place. */
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public String getUnit() { return unit; }
    public int getQuantityOnHand() { return quantityOnHand; }
    public void setQuantityOnHand(int quantityOnHand) { this.quantityOnHand = quantityOnHand; }

    /** Builds a cart line for the given quantity using this row's fixed price. */
    public CartItem toCartItem(int quantity) {
        return new CartItem(productId, name, sku, unitPrice, quantity);
    }
}
