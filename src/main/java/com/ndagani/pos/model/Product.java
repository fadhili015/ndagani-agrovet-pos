package com.ndagani.pos.model;

import java.math.BigDecimal;

/**
 * A product the shop sells — for example a 50&nbsp;kg bag of DAP fertilizer,
 * a 2&nbsp;kg packet of maize seed or a vial of penicillin.
 *
 * <p>Money is held in {@link BigDecimal} rather than {@code double} so that
 * prices and totals round predictably at the till; the corresponding
 * {@code unit_price} column is a MySQL {@code DECIMAL(10,2)}.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class Product {

    private int id;
    private int categoryId;
    private String name;
    private String sku;
    private BigDecimal unitPrice;
    private String unit;

    public Product() {
    }

    public Product(int id, int categoryId, String name, String sku,
                   BigDecimal unitPrice, String unit) {
        this.id = id;
        this.categoryId = categoryId;
        this.name = name;
        this.sku = sku;
        this.unitPrice = unitPrice;
        this.unit = unit;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getCategoryId() { return categoryId; }
    public void setCategoryId(int categoryId) { this.categoryId = categoryId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    @Override
    public String toString() {
        return name + " (" + sku + ')';
    }
}
