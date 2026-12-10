package com.ndagani.pos.model;

/**
 * A user of the system — a cashier, a supervisor or the administrator.
 *
 * <p>The SHA-256 hash of the password is stored, never the plain-text
 * password itself (see {@link com.ndagani.pos.util.PasswordUtil}). The
 * {@code active} flag lets the administrator deactivate a cashier
 * without deleting their sales history.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class User {

    private int id;
    private String username;
    private String passwordHash;
    private UserRole role;
    private String fullName;
    private boolean active;

    public User() {
    }

    public User(int id, String username, String passwordHash,
                UserRole role, String fullName, boolean active) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.fullName = fullName;
        this.active = active;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    @Override
    public String toString() {
        return "User{" + id + ", " + username + ", " + role + '}';
    }
}
