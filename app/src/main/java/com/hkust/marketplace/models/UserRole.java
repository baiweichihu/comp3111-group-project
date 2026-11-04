package com.hkust.marketplace.models;

public enum UserRole {
    BUYER("Buyer"),
    SELLER("Seller"),
    ADMIN("Admin");

    private final String label;

    UserRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
