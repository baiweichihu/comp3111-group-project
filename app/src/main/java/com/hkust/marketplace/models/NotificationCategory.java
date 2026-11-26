package com.hkust.marketplace.models;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * The closed vocabulary of notification categories, shared by all three actors.
 *
 * <p>Every notification the system stores carries exactly one of these values, so a screen never
 * has to guess whether "System" means the same thing it meant somewhere else. The administrator
 * receives only four of them (UC-C2 step 3): {@link #SUBMISSION}, {@link #MODERATION},
 * {@link #ACCOUNT} and {@link #SYSTEM}. The rest belong to buyers and sellers and never reach the
 * admin board, which is what {@link #adminCategories()} and {@link #reachesAdmin()} express.
 *
 * <p>{@link #getLabel()} is the wording shown on screen, so a category can be renamed without
 * touching the screens that display it.
 */
public enum NotificationCategory {
    /** An offer was placed, accepted, declined or countered. */
    OFFER("Offer"),
    /** A message arrived on a chat thread. */
    CHAT("Chat"),
    /** A borrow is due or overdue. */
    REMINDER("Reminder"),
    /** A listing changed state in a way its seller must know about. */
    LISTING("Listing"),
    /** A review was written. */
    RATING("Rating"),
    /** An account was edited, deactivated, reactivated or deleted. */
    ACCOUNT("Account"),
    /** Anything the platform reports without a user action behind it. */
    SYSTEM("System"),
    /** A submission arrived, was approved or was rejected (UC-S1 to UC-A1). */
    SUBMISSION("Submission"),
    /** A listing was reported, a seller flagged a rating, or a decision was taken on a report
     * (UC-B1 to UC-A3). */
    MODERATION("Moderation"),
    /** A deal changed state outside the offer flow, such as being marked complete or returned. */
    DEAL("Deal");

    /* UC-C2 step 3: the four categories an administrator receives. */
    private static final Set<NotificationCategory> ADMIN_CATEGORIES =
            Collections.unmodifiableSet(EnumSet.of(SUBMISSION, MODERATION, ACCOUNT, SYSTEM));

    private final String label;

    NotificationCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean reachesAdmin() {
        return ADMIN_CATEGORIES.contains(this);
    }

    /**
     * The categories the admin notification board filters and displays.
     *
     * @return an unmodifiable set of exactly four values
     */
    public static Set<NotificationCategory> adminCategories() {
        return ADMIN_CATEGORIES;
    }
}
