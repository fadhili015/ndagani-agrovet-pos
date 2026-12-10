package com.ndagani.pos.viewmodel;

import com.ndagani.pos.model.PaymentType;
import com.ndagani.pos.model.SaleItem;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * View-model for a completed sale receipt, as shown to the customer in the
 * JavaFX POS client after checkout and listed in the back-office reports.
 *
 * <p>Bundles the sale header with its line items and the cashier's name so
 * the UI does not have to re-query. Populated by
 * {@link com.ndagani.pos.dao.SaleDao#receiptDetails}.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class SaleReceipt {

    private final int saleId;
    private final String receiptNo;
    private final LocalDateTime saleDate;
    private final String cashierName;
    private final PaymentType paymentType;
    private final BigDecimal totalAmount;
    private final BigDecimal amountPaid;
    private final String mpesaReference;
    private final List<SaleItem> items;

    public SaleReceipt(int saleId, String receiptNo, LocalDateTime saleDate,
                       String cashierName, PaymentType paymentType,
                       BigDecimal totalAmount, BigDecimal amountPaid,
                       String mpesaReference, List<SaleItem> items) {
        this.saleId = saleId;
        this.receiptNo = receiptNo;
        this.saleDate = saleDate;
        this.cashierName = cashierName;
        this.paymentType = paymentType;
        this.totalAmount = totalAmount;
        this.amountPaid = amountPaid;
        this.mpesaReference = mpesaReference;
        this.items = items;
    }

    public int getSaleId() { return saleId; }
    public String getReceiptNo() { return receiptNo; }
    public LocalDateTime getSaleDate() { return saleDate; }
    public String getCashierName() { return cashierName; }
    public PaymentType getPaymentType() { return paymentType; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getAmountPaid() { return amountPaid; }
    public String getMpesaReference() { return mpesaReference; }
    public List<SaleItem> getItems() { return items; }

    /** Change due to the customer when payment is cash and over-tendered. */
    public BigDecimal getChangeDue() {
        return amountPaid.subtract(totalAmount);
    }
}
