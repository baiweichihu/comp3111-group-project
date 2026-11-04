package com.hkust.marketplace.models;

public enum ListingStatus {
    PENDING_REVIEW("Pending Review"),
    LIVE("Live"),
    REJECTED("Rejected"),
    RESERVED("Reserved"),
    SOLD("Sold"),
    LENT("Lent"),
    GIVEN("Given"),
    REMOVED("Removed");

    private final String label;

    ListingStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
