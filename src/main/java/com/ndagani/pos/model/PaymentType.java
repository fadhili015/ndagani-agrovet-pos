package com.ndagani.pos.model;

/**
 * Payment methods accepted at the Ndagani Agrovet point of sale.
 *
 * <p>The string value of each constant is what is stored in the
 * {@code payment_type} column of the {@code sales} table. Adding a new
 * payment method later (for example a card payment) is therefore a
 * one-line change here plus the matching schema column widening; the
 * column is a {@code VARCHAR(20)} so it tolerates future additions.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public enum PaymentType {
    /** Cash handed over at the till. Recorded with the amount tendered. */
    CASH,
    /** Safaricom M-Pesa mobile-money transfer. Recorded with the STK push reference. */
    MPESA;

    /**
     * Parses a payment-type string coming back from the database.
     *
     * @param text the raw {@code payment_type} column value
     * @return the matching payment type
     * @throws IllegalArgumentException if the value is not recognised
     */
    public static PaymentType fromString(String text) {
        return PaymentType.valueOf(text.trim().toUpperCase());
    }
}
