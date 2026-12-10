package com.ndagani.pos.model;

import java.math.BigDecimal;

/**
 * One line of the point-of-sale shopping cart, before it is committed to a
 * sale.
 *
 * <p>The JavaFX POS client builds a list of these as the cashier clicks
 * products and edits quantities; the list is handed to
 * {@link com.ndagani.pos.dao.SaleDao#checkout} which converts each line into
 * a persisted {@link SaleItem} inside one database transaction.</p>
 *
 * <p>{@code unitPrice} is captured at the moment the product was added so
 * that a price update arriving over RMI mid-sale does not change what the
 * customer is charged for lines already in the cart.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class CartItem {

    private final int productId;
    private final String productName;
    private final String sku;
    private final BigDecimal unitPrice;
    private int quantity;

    public CartItem(int productId, String productName, String sku,
                    BigDecimal unitPrice, int quantity) {
        this.productId = productId;
        this.productName = productName;
        this.sku = sku;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
    }

    public int getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getSku() { return sku; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    /** Price &times; quantity for this line. */
    public BigDecimal getLineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    @Override
    public String toString() {
        return productName + " x" + quantity + " = " + getLineTotal();
    }
}
