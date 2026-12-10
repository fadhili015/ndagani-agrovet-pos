package com.ndagani.pos.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * SHA-256 password hashing for the {@code users} table.
 *
 * <p>The case study requires passwords to be "hashed using SHA-256 or a
 * comparable secure method". This utility produces the 64-character
 * lowercase-hex digest that the {@code password_hash} column stores and
 * that {@code seed.sql} pre-computes for the three demo accounts.</p>
 *
 * <p><b>Production note.</b> Plain SHA-256 (no salt) is acceptable for this
 * academic demonstration because it meets the stated requirement, but it is
 * vulnerable to rainbow-table and dictionary attacks. For a production
 * agrovet deployment the recommended upgrade is PBKDF2 / bcrypt / argon2
 * with a per-user salt - see the README "Hibernate or JPA" and security
 * notes. The {@link #verify(String, String)} method signature would not
 * change.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public final class PasswordUtil {

    private PasswordUtil() {
        // utility class - not instantiable
    }

    /**
     * Hashes a plain-text password with SHA-256.
     *
     * @param plain the plain-text password; must not be {@code null}
     * @return the 64-character lowercase-hex digest
     */
    public static String hash(String plain) {
        if (plain == null) {
            throw new IllegalArgumentException("password must not be null");
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(plain.getBytes(StandardCharsets.UTF_8));
            return toHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is mandated by the Java platform spec, so this is fatal.
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    /**
     * Checks a plain-text password against a stored SHA-256 hex digest.
     *
     * @param plain     the plain-text password typed at login
     * @param storedHash the 64-char hex digest from the {@code users} table
     * @return {@code true} if the password matches
     */
    public static boolean verify(String plain, String storedHash) {
        if (plain == null || storedHash == null) {
            return false;
        }
        return storedHash.equalsIgnoreCase(hash(plain));
    }

    /** Lowercase hex encoding of a byte array. */
    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
