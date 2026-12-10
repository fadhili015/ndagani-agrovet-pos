package com.ndagani.pos.viewmodel;

import java.math.BigDecimal;

/**
 * One row of the "sales by product" report: how many units of a product
 * were sold in the selected period and the revenue they generated.
 *
 * @author Ndagani Agrovet Development Team
 */
public class SalesByProductRow {

    private final int productId;
    private final String productName;
    private final String sku;
    private final int quantitySold;
    private final BigDecimal revenue;

    public SalesByProductRow(int productId, String productName, String sku,
                             int quantitySold, BigDecimal revenue) {
        this.productId = productId;
        this.productName = productName;
        this.sku = sku;
        this.quantitySold = quantitySold;
        this.revenue = revenue;
    }

    public int getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getSku() { return sku; }
    public int getQuantitySold() { return quantitySold; }
    public BigDecimal getRevenue() { return revenue; }
}
