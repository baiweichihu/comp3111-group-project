package com.hkust.marketplace.models;

public enum ListingType {
    SELL("Sell"),
    LEND("Lend"),
    GIVEAWAY("Giveaway");

    private final String label;

    ListingType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
