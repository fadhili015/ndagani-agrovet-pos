package com.ndagani.pos.viewmodel;

import com.ndagani.pos.model.PaymentType;

import java.math.BigDecimal;

/**
 * One row of the "sales by payment type" report: how many sales and what
 * total revenue for a payment method in the selected period.
 *
 * @author Ndagani Agrovet Development Team
 */
public class SalesByPaymentRow {

    private final PaymentType paymentType;
    private final int saleCount;
    private final BigDecimal total;

    public SalesByPaymentRow(PaymentType paymentType, int saleCount, BigDecimal total) {
        this.paymentType = paymentType;
        this.saleCount = saleCount;
        this.total = total;
    }

    public PaymentType getPaymentType() { return paymentType; }
    public int getSaleCount() { return saleCount; }
    public BigDecimal getTotal() { return total; }
}
