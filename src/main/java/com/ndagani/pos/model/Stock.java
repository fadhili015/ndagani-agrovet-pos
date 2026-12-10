package com.ndagani.pos.model;

import java.time.LocalDateTime;

/**
 * The physical stock balance for a single product.
 *
 * <p>One row per product (the {@code product_id} is both primary and
 * foreign key). {@code quantity_on_hand} is reduced atomically inside the
 * sale transaction in {@link com.ndagani.pos.dao.SaleDao#checkout} so the
 * "12 bags in the book, 4 on the shelf" problem described in the case
 * study can never recur.</p>
 *
 * <p>{@code last_counted_at} records the Saturday manual count the shop
 * still performs; the {@code last_updated_at} column records every
 * automatic movement (sale or back-office adjustment).</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class Stock {

    private int productId;
    private int quantityOnHand;
    private int reorderLevel;
    private LocalDateTime lastUpdatedAt;
    private LocalDateTime lastCountedAt;

    public Stock() {
    }

    public Stock(int productId, int quantityOnHand, int reorderLevel,
                 LocalDateTime lastUpdatedAt, LocalDateTime lastCountedAt) {
        this.productId = productId;
        this.quantityOnHand = quantityOnHand;
        this.reorderLevel = reorderLevel;
        this.lastUpdatedAt = lastUpdatedAt;
        this.lastCountedAt = lastCountedAt;
    }

    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }

    public int getQuantityOnHand() { return quantityOnHand; }
    public void setQuantityOnHand(int quantityOnHand) { this.quantityOnHand = quantityOnHand; }

    public int getReorderLevel() { return reorderLevel; }
    public void setReorderLevel(int reorderLevel) { this.reorderLevel = reorderLevel; }

    public LocalDateTime getLastUpdatedAt() { return lastUpdatedAt; }
    public void setLastUpdatedAt(LocalDateTime lastUpdatedAt) { this.lastUpdatedAt = lastUpdatedAt; }

    public LocalDateTime getLastCountedAt() { return lastCountedAt; }
    public void setLastCountedAt(LocalDateTime lastCountedAt) { this.lastCountedAt = lastCountedAt; }

    @Override
    public String toString() {
        return "Stock{product=" + productId + ", qty=" + quantityOnHand + '}';
    }
}
