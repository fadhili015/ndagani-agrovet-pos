package com.ndagani.pos.viewmodel;

import java.time.LocalDateTime;

/**
 * View-model row for the supervisor's stock screen and the back-office
 * stock panel: one product's catalogue details joined with its stock
 * balance.
 *
 * <p>Populated by {@link com.ndagani.pos.dao.StockDao#findAllWithProduct}.
 * Kept separate from the {@link com.ndagani.pos.model.Stock} entity so the
 * DAO can return a ready-to-render row in one query instead of N+1.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class StockViewRow {

    private final int productId;
    private final String productName;
    private final String sku;
    private final String category;
    private final String unit;
    private final int quantityOnHand;
    private final int reorderLevel;
    private final LocalDateTime lastUpdatedAt;
    private final LocalDateTime lastCountedAt;

    public StockViewRow(int productId, String productName, String sku, String category,
                        String unit, int quantityOnHand, int reorderLevel,
                        LocalDateTime lastUpdatedAt, LocalDateTime lastCountedAt) {
        this.productId = productId;
        this.productName = productName;
        this.sku = sku;
        this.category = category;
        this.unit = unit;
        this.quantityOnHand = quantityOnHand;
        this.reorderLevel = reorderLevel;
        this.lastUpdatedAt = lastUpdatedAt;
        this.lastCountedAt = lastCountedAt;
    }

    public int getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getSku() { return sku; }
    public String getCategory() { return category; }
    public String getUnit() { return unit; }
    public int getQuantityOnHand() { return quantityOnHand; }
    public int getReorderLevel() { return reorderLevel; }
    public LocalDateTime getLastUpdatedAt() { return lastUpdatedAt; }
    public LocalDateTime getLastCountedAt() { return lastCountedAt; }

    /** {@code true} when stock has fallen to or below the reorder level. */
    public boolean isLow() {
        return quantityOnHand <= reorderLevel;
    }
}
