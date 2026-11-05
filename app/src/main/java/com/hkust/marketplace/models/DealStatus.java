package com.hkust.marketplace.models;

/**
 * Lifecycle of a trade between a buyer and a seller (1.1.10).
 *
 * <p>A deal starts as {@link #IN_PROGRESS}; an accepted offer is the only thing that creates one.
 * The in-memory store wrote a settled deal as the free string {@code "Accepted"} and started new ones
 * as {@code "Pending"}; neither spelling survives here, because a closed set of values is what makes
 * the filter of 3.5 writable and keeps a typo out of the column.
 *
 * <p>{@link #getLabel()} is the wording the screens print, so renaming a state does not touch the
 * screens that display it.
 */
public enum DealStatus {
    /** Agreed but not yet handed over. */
    IN_PROGRESS("In Progress"),
    /** Handed over and finished. The old store called this "Accepted". */
    COMPLETED("Completed"),
    /** Handed over and given back, for a lend. */
    RETURNED("Returned"),
    /** Called off before completion, which a takedown of the listing also causes (BR-23). */
    CANCELLED("Cancelled");

    private final String label;

    DealStatus(String label) {
        this.label = label;
    }

    /** Wording the screens print; the constant name itself is not for display. */
    public String getLabel() {
        return label;
    }
}
