package com.hkust.marketplace.models;

import java.time.LocalDateTime;
import java.util.Objects;

public class Notification {
    private String id;
    private String username; // recipient
    private String title;
    private String message;
    /* 1.1.8 One closed vocabulary for all three actors; an administrator receives four of the ten. */
    private NotificationCategory category;
    private LocalDateTime timestamp;
    private boolean read;
    /* 1.2.20 / UC-C2 step 5 The record a click on this notification opens. Kept as two text fields
     * rather than a reference because the targets are unrelated records -- a listing, an account, a
     * report -- and 3.6.5 already treats a target that has since been deleted as normal. */
    private String targetType;
    private String targetId;

    public Notification() {
        this.timestamp = LocalDateTime.now();
        this.read = false;
        this.category = NotificationCategory.SYSTEM;
    }

    /**
     * Creates a notification with one of the ten categories.
     *
     * <p>The category is an enumeration rather than a string so that the four categories the
     * administrator receives can be filtered without comparing text, and so that a typo cannot
     * create a category that no filter matches.
     *
     * @param username recipient of the notification
     * @param title    one-line summary
     * @param message  body text
     * @param category one of {@link NotificationCategory}; must not be null
     * @throws NullPointerException if {@code category} is null
     */
    public Notification(String username, String title, String message, NotificationCategory category) {
        this();
        this.username = username;
        this.title = title;
        this.message = message;
        this.category = Objects.requireNonNull(category, "category");
    }

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public NotificationCategory getCategory() { return category; }
    public void setCategory(NotificationCategory category) { this.category = category; }

    /* Wording the screens print; the constant name itself is not for display. */
    public String getCategoryLabel() { return category == null ? "-" : category.getLabel(); }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }

    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }

    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }
}
