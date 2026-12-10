package com.ndagani.pos.javafx;

import com.ndagani.pos.model.CartItem;
import com.ndagani.pos.model.PaymentType;
import com.ndagani.pos.model.Sale;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Formats completed sales as compact, aligned receipt text. */
final class ReceiptFormatter {

    private static final int RECEIPT_WIDTH = 36;
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT);

    private ReceiptFormatter() {
    }

    static String format(Sale sale, List<CartItem> items, String servedBy) {
        Objects.requireNonNull(sale, "sale");
        Objects.requireNonNull(items, "items");
        PaymentType paymentType = Objects.requireNonNull(
                sale.getPaymentType(), "sale payment type");

        StringBuilder receipt = new StringBuilder();
        receipt.append(center("NDAGANI AGROVET")).append('\n');
        receipt.append(center("SALES RECEIPT")).append('\n');
        receipt.append(separator()).append('\n');
        if (sale.getReceiptNo() != null && !sale.getReceiptNo().isBlank()) {
            receipt.append("Receipt: ").append(sale.getReceiptNo()).append('\n');
        }
        if (sale.getSaleDate() != null) {
            receipt.append("Date: ").append(DATE_FORMAT.format(sale.getSaleDate()))
                    .append('\n');
        }
        receipt.append(separator()).append('\n');
        receipt.append("ITEM\n");

        for (CartItem item : items) {
            appendWrapped(receipt, item.getProductName());
            receipt.append(itemRow(item)).append('\n');
        }

        receipt.append(separator()).append('\n');
        appendAmount(receipt, "Total:", sale.getTotalAmount());
        receipt.append("Payment: ")
                .append(paymentType == PaymentType.MPESA ? "M-Pesa" : "Cash")
                .append('\n');
        appendAmount(receipt, "Amount paid:", sale.getAmountPaid());
        if (paymentType == PaymentType.CASH
                && sale.getAmountPaid() != null && sale.getTotalAmount() != null) {
            appendAmount(receipt, "Change due:",
                    sale.getAmountPaid().subtract(sale.getTotalAmount()));
        } else if (paymentType == PaymentType.MPESA
                && sale.getMpesaReference() != null
                && !sale.getMpesaReference().isBlank()) {
            receipt.append("M-Pesa ref: ").append(sale.getMpesaReference()).append('\n');
        }
        receipt.append(separator()).append('\n');
        receipt.append("Served by: ")
                .append(servedBy == null || servedBy.isBlank() ? "Unknown" : servedBy)
                .append('\n');
        receipt.append(center("Thank you")).append('\n');
        return receipt.toString();
    }

    private static String itemRow(CartItem item) {
        String left = item.getQuantity() + " x " + money(item.getUnitPrice());
        String right = money(item.getLineTotal());
        int spaces = RECEIPT_WIDTH - left.length() - right.length();
        if (spaces < 1) {
            return left + "\n" + leftPad(right);
        }
        return left + " ".repeat(spaces) + right;
    }

    private static void appendAmount(StringBuilder receipt, String label, BigDecimal amount) {
        if (amount == null) {
            return;
        }
        String value = money(amount);
        int spaces = RECEIPT_WIDTH - label.length() - value.length();
        if (spaces < 1) {
            receipt.append(label).append('\n').append(leftPad(value)).append('\n');
        } else {
            receipt.append(label).append(" ".repeat(spaces)).append(value).append('\n');
        }
    }

    private static void appendWrapped(StringBuilder receipt, String text) {
        String remaining = text == null ? "" : text.replaceAll("\\s+", " ").trim();
        if (remaining.isEmpty()) {
            remaining = "(unnamed item)";
        }
        while (remaining.length() > RECEIPT_WIDTH) {
            int breakAt = remaining.lastIndexOf(' ', RECEIPT_WIDTH);
            if (breakAt <= 0) {
                breakAt = RECEIPT_WIDTH;
            }
            receipt.append(remaining, 0, breakAt).append('\n');
            remaining = remaining.substring(breakAt).trim();
        }
        receipt.append(remaining).append('\n');
    }

    private static String money(BigDecimal amount) {
        return "KSh " + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String leftPad(String value) {
        return " ".repeat(Math.max(0, RECEIPT_WIDTH - value.length())) + value;
    }

    private static String center(String value) {
        int padding = Math.max(0, (RECEIPT_WIDTH - value.length()) / 2);
        return " ".repeat(padding) + value;
    }

    private static String separator() {
        return "-".repeat(RECEIPT_WIDTH);
    }
}
