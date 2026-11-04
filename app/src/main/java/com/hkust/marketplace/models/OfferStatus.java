package com.hkust.marketplace.models;

/**
 * Lifecycle of an offer, a borrow request or a giveaway claim.
 *
 * <p>The five values are the ones fixed by the buyer part (Section 3.2 and the enumeration table
 * in Section 6): a buyer makes a {@code Pending} offer, the seller may counter it so it becomes
 * {@code Countered}, the buyer may accept the offer or the counter so it becomes
 * {@code Accepted}, the buyer may withdraw it so it becomes {@code Withdrawn}, and an
 * administrator's takedown of the listing turns every open offer into {@code Declined} (BR-23).
 *
 * <p>{@code Declined} is also the outcome of a plain refusal by the seller, and {@code Accepted}
 * is what makes a deal exist: an accepted offer is the only path to a {@code Deal}.
 */
public enum OfferStatus {
    PENDING("Pending"),
    COUNTERED("Countered"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
    WITHDRAWN("Withdrawn");

    private final String label;

    OfferStatus(String label) {
        this.label = label;
    }

    /** Wording the screens print; the constant name itself is not for display. */
    public String getLabel() {
        return label;
    }

    /** Tells whether the offer still waits on somebody, which is what BR-9 and BR-23 count. */
    public boolean isOpen() {
        return this == PENDING || this == COUNTERED;
    }
}
