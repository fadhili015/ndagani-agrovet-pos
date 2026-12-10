package com.ndagani.pos.javafx;

import com.ndagani.pos.model.CartItem;
import com.ndagani.pos.model.PaymentType;
import com.ndagani.pos.model.Sale;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReceiptFormatterTest {

    @Test
    void cashReceiptIncludesAllItemsAndSeparatesChangeFromCashier() {
        Sale sale = sale(PaymentType.CASH, "700.00", "1100.00");
        List<CartItem> items = List.of(
                item("Maize Seed", "200.00", 2),
                item("Dairy Meal", "300.00", 1));

        String receipt = ReceiptFormatter.format(sale, items, "Mary Njoki");

        assertTrue(receipt.contains("RCP-100001"));
        assertTrue(receipt.contains("2026-12-09 02:10"));
        assertTrue(receipt.contains("Maize Seed"));
        assertTrue(receipt.contains("2 x KSh 200.00"));
        assertTrue(receipt.contains("KSh 400.00"));
        assertTrue(receipt.contains("Dairy Meal"));
        assertTrue(receipt.contains("1 x KSh 300.00"));
        assertTrue(receipt.contains("Total:"));
        assertTrue(receipt.contains("Amount paid:"));
        assertTrue(receipt.contains("Change due:"));
        assertTrue(receipt.contains("Change due:" + " ".repeat(15) + "KSh 400.00\n"
                + "-".repeat(36) + "\nServed by: Mary Njoki\n"));
    }

    @Test
    void mpesaReceiptIncludesReferenceAndAmountWithoutChange() {
        Sale sale = sale(PaymentType.MPESA, "500.00", "500.00");
        sale.setMpesaReference("QGH7KX9L21");

        String receipt = ReceiptFormatter.format(sale,
                List.of(item("Long-lasting animal feed supplement (25kg)", "500.00", 1)),
                "Mary Njoki");

        assertTrue(receipt.contains("Long-lasting animal feed supplement\n(25kg)"));
        assertTrue(receipt.contains("Payment: M-Pesa"));
        assertTrue(receipt.contains("Amount paid:"));
        assertTrue(receipt.contains("M-Pesa ref: QGH7KX9L21"));
        assertTrue(receipt.contains("Served by: Mary Njoki"));
        assertFalse(receipt.contains("Change due:"));
    }

    private static Sale sale(PaymentType type, String total, String paid) {
        return new Sale(1, LocalDateTime.of(2026, 12, 9, 2, 10), 3, type,
                new BigDecimal(total), new BigDecimal(paid),
                "RCP-100001", null);
    }

    private static CartItem item(String name, String price, int quantity) {
        return new CartItem(1, name, "SKU-1", new BigDecimal(price), quantity);
    }
}
