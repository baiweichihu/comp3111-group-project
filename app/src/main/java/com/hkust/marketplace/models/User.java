package com.hkust.marketplace.models;

import com.hkust.marketplace.utils.PasswordHasher;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * One account, as the users table stores it.
 *
 * <p>The row carries both an identifier and a username: records written by this account point at
 * the identifier, while every screen prints the username (9.3.12). Reads and writes go through
 * {@code UserRepository}; the rules about who may create, edit, deactivate or delete an account are
 * in {@code UserService}.
 *
 * <p>Passwords never reach the row in plaintext (BR-4): the constructor hashes what it is given, and
 * {@code AuthService} verifies a typed password against that hash. A user read back from the database
 * is rebuilt with {@code new User()} and {@code setPasswordHash(...)}, so the stored hash is not
 * hashed a second time.
 */
public class User {
    /*
     * 9.3.12 The record identifier, and the column listings, deals and reviews point at. The username
     * below is only the login name and the text a screen prints: BR-27 lets a deleted name be
     * registered again, so tying records to it would hand a new account the history of an old one.
     */
    private String id;
    private String username;
    private String fullName;
    /** PBKDF2 hash of the password, never the password itself (BR-4). */
    private String passwordHash;
    private UserRole role;
    private String residenceHall;   // Buyer optional
    private String bio;             // Seller optional
    private String preferredMeetup; // Seller optional
    private boolean active = true;
    private LocalDateTime createdAt;
    private double averageRating;   // For sellers
    private int ratingCount;

    public User() {
        this.createdAt = LocalDateTime.now();
    }

    /**
     * Creates an account whose password is hashed before it is stored (BR-4).
     *
     * <p>{@code password} is the raw password, not a hash. Hashing happens here rather than in the
     * register controllers so that every caller -- the seed data, buyer registration, seller
     * registration and the tests -- keeps passing plaintext and still ends up with a hash in the
     * store. A caller that already holds a hash must use {@link #setPasswordHash(String)} instead.
     *
     * @param username the unique login name, unique across all three roles
     * @param fullName the display name
     * @param password the raw password, hashed with {@link PasswordHasher#hash(String)}
     * @param role     the account type
     */
    public User(String username, String fullName, String password, UserRole role) {
        this();
        this.username = username;
        this.fullName = fullName;
        /* 2.1.5 Hash on the way in, so no caller can store a raw password (BR-4). */
        this.passwordHash = PasswordHasher.hash(password);
        this.role = role;
    }

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    /*
     * 2.1.5 / 3.3 / 3.4 setPasswordHash takes a hash, never a raw password. The two admin flows
     * that change a password still need a setRawPassword(raw) helper that hashes first; strength
     * checks stay in PasswordPolicy so the rules do not end up in two places.
     */
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    /**
     * Stores a password handed in as the user typed it, hashing it here (BR-4).
     *
     * <p>Used by the two admin flows that write a password on someone's behalf: resetting another
     * account's password (UC-A2 step 8.1.5) and changing the administrator's own password
     * (UC-C1). Strength is checked by the caller before this is called -- {@link
     * com.hkust.marketplace.validation.UserValidator#validateNewPassword(String)} in the first
     * case -- so that the policy stays in one place.
     *
     * @param rawPassword the plaintext password, never a hash
     * @throws IllegalArgumentException if {@code rawPassword} is null or empty, which the caller
     *                                  rules out by refusing to save an empty password field
     */
    public void setRawPassword(String rawPassword) {
        this.passwordHash = PasswordHasher.hash(rawPassword);
    }

    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }

    public String getResidenceHall() { return residenceHall; }
    public void setResidenceHall(String residenceHall) { this.residenceHall = residenceHall; }

    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }

    public String getPreferredMeetup() { return preferredMeetup; }
    public void setPreferredMeetup(String preferredMeetup) { this.preferredMeetup = preferredMeetup; }

    public List<String> getPreferredMeetupLocations() {
        if (preferredMeetup == null || preferredMeetup.isBlank()) {
            return List.of();
        }
        return Arrays.stream(preferredMeetup.split("\\|"))
                .map(String::trim)
                .filter(location -> !location.isEmpty())
                .toList();
    }

    public void setPreferredMeetupLocations(List<String> locations) {
        preferredMeetup = locations == null || locations.isEmpty()
                ? null : String.join("|", locations);
    }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public double getAverageRating() { return averageRating; }
    public void setAverageRating(double averageRating) { this.averageRating = averageRating; }

    public int getRatingCount() { return ratingCount; }
    public void setRatingCount(int ratingCount) { this.ratingCount = ratingCount; }

    @Override
    public String toString() {
        return fullName + " (@" + username + ")";
    }
}
