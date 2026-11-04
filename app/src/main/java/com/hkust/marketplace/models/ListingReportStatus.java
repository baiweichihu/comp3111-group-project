package com.hkust.marketplace.models;

/**
 * Where a buyer's report about a listing stands (1.1.7 / BR-29).
 *
 * <p>There is no state between {@link #OPEN} and a decision: an administrator either dismisses the
 * report, leaving the listing as it is, or takes the listing down, which marks every open report on
 * that listing as {@link #ACTIONED}. Keeping the set this small is what makes "open reports"
 * countable for the badge of 3.9.8 and for the queue of 3.9.2.
 */
public enum ListingReportStatus {
    OPEN("Open"),
    DISMISSED("Dismissed"),
    ACTIONED("Actioned");

    private final String label;

    ListingReportStatus(String label) {
        this.label = label;
    }

    /** Wording the screens print; the constant name itself is not for display. */
    public String getLabel() {
        return label;
    }
}
