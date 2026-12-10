package com.ndagani.pos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A completed sale (one receipt).
 *
 * <p>One {@code Sale} owns many {@link SaleItem}s. The {@code receipt_no}
 * is shown to the customer and printed on the till slip; the optional
 * {@code mpesa_reference} carries the Safaricom transaction code when the
 * customer paid by M-Pesa.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class Sale {

    private int id;
    private LocalDateTime saleDate;
    private int cashierId;
    private PaymentType paymentType;
    private BigDecimal totalAmount;
    private BigDecimal amountPaid;
    private String receiptNo;
    private String mpesaReference;

    public Sale() {
    }

    public Sale(int id, LocalDateTime saleDate, int cashierId, PaymentType paymentType,
                BigDecimal totalAmount, BigDecimal amountPaid,
                String receiptNo, String mpesaReference) {
        this.id = id;
        this.saleDate = saleDate;
        this.cashierId = cashierId;
        this.paymentType = paymentType;
        this.totalAmount = totalAmount;
        this.amountPaid = amountPaid;
        this.receiptNo = receiptNo;
        this.mpesaReference = mpesaReference;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public LocalDateTime getSaleDate() { return saleDate; }
    public void setSaleDate(LocalDateTime saleDate) { this.saleDate = saleDate; }

    public int getCashierId() { return cashierId; }
    public void setCashierId(int cashierId) { this.cashierId = cashierId; }

    public PaymentType getPaymentType() { return paymentType; }
    public void setPaymentType(PaymentType paymentType) { this.paymentType = paymentType; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public BigDecimal getAmountPaid() { return amountPaid; }
    public void setAmountPaid(BigDecimal amountPaid) { this.amountPaid = amountPaid; }

    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }

    public String getMpesaReference() { return mpesaReference; }
    public void setMpesaReference(String mpesaReference) { this.mpesaReference = mpesaReference; }

    @Override
    public String toString() {
        return "Sale{" + receiptNo + ", " + paymentType + ", " + totalAmount + '}';
    }
}
