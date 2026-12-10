package com.ndagani.pos.model;

import java.math.BigDecimal;

/**
 * One line of a sale — a quantity of a single product at a unit price.
 *
 * <p>The {@code unit_price} is copied onto the line at the moment of sale
 * so that a later price change (via the RMI head-office service, for
 * example) does not alter historic receipts.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class SaleItem {

    private int id;
    private int saleId;
    private int productId;
    private String productName;
    private int quantity;
    private BigDecimal unitPrice;
    private BigDecimal lineTotal;

    public SaleItem() {
    }

    public SaleItem(int id, int saleId, int productId, String productName,
                    int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
        this.id = id;
        this.saleId = saleId;
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getSaleId() { return saleId; }
    public void setSaleId(int saleId) { this.saleId = saleId; }

    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public BigDecimal getLineTotal() { return lineTotal; }
    public void setLineTotal(BigDecimal lineTotal) { this.lineTotal = lineTotal; }

    @Override
    public String toString() {
        return productName + " x" + quantity + " = " + lineTotal;
    }
}
