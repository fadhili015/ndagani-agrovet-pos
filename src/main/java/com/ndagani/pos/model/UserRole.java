package com.ndagani.pos.model;

/**
 * The three roles supported by the Ndagani POS system.
 *
 * <p>Used by both the JavaFX POS client and the Swing back office to drive
 * menu visibility and to guard restricted operations. The string value of
 * each constant matches the {@code role} column of the {@code users} table
 * in {@code ndagani_pos}.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public enum UserRole {
    /** Records sales only. */
    CASHIER,
    /** Records sales, views stock levels and synchronises stock with head office. */
    SUPERVISOR,
    /** Full access; can open the Swing back office. */
    ADMIN;

    /**
     * Parses a role string coming back from the database into a safe enum value.
     *
     * @param text the raw {@code role} column value; never {@code null}
     * @return the matching role
     * @throws IllegalArgumentException if the value is not a recognised role
     */
    public static UserRole fromString(String text) {
        return UserRole.valueOf(text.trim().toUpperCase());
    }
}
