package com.hkust.marketplace.models;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One buyer's request on one listing: a price offer for a sale, a borrow request for a lend, or a
 * claim on a giveaway.
 *
 * <p>The three kinds share the same lifecycle ({@link OfferStatus}) and differ only in the value
 * they carry, so one class covers them. The buyer part's domain model draws an abstract
 * {@code Offer} with three subclasses; that split can be introduced later without changing the
 * queries this class serves, because every caller asks by listing, by buyer or by status rather
 * than by subclass.
 *
 * <p>The seller's username is copied onto the offer so that a takedown can reach the affected
 * buyers without a second lookup, and so that an offer survives the deletion of the listing
 * (BR-27 keeps the trading record).
 */
public class Offer {

    private String id;
    private String listingId;
    private String listingTitle;
    /* 9.3.12 The two accounts, while they exist; the usernames beside them are what a screen prints
     * and what still reads after an account is gone (BR-27). */
    private String buyerId;
    private String buyerUsername;
    private String sellerId;
    private String sellerUsername;
    /** Whether the listing is a sale, a lend or a giveaway, which decides what {@link #price} and
     *  {@link #borrowStart} mean. */
    private ListingType kind;
    private Double price;
    private LocalDate beganBorrowDate;
    /** Precise start of a borrow request. A calendar date cannot express the 5-second minimum. */
    private LocalDateTime borrowStartAt;
    /** Precise end of a borrow request. */
    private LocalDateTime borrowEndAt;
    private LocalDateTime createdAt;
    private OfferStatus status;

    public Offer() {
        this.createdAt = LocalDateTime.now();
        this.status = OfferStatus.PENDING;
    }

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getListingId() { return listingId; }
    public void setListingId(String listingId) { this.listingId = listingId; }

    public String getListingTitle() { return listingTitle; }
    public void setListingTitle(String listingTitle) { this.listingTitle = listingTitle; }

    public String getBuyerId() { return buyerId; }
    public void setBuyerId(String buyerId) { this.buyerId = buyerId; }

    public String getBuyerUsername() { return buyerUsername; }
    public void setBuyerUsername(String buyerUsername) { this.buyerUsername = buyerUsername; }

    public String getSellerId() { return sellerId; }
    public void setSellerId(String sellerId) { this.sellerId = sellerId; }

    public String getSellerUsername() { return sellerUsername; }
    public void setSellerUsername(String sellerUsername) { this.sellerUsername = sellerUsername; }

    public ListingType getKind() { return kind; }
    public void setKind(ListingType kind) { this.kind = kind; }

    public Double getPrice() { return price; }
    public void setPrice(Double price) { this.price = price; }

    public LocalDate getBeganBorrowDate() { return beganBorrowDate; }
    public void setBeganBorrowDate(LocalDate beganBorrowDate) { this.beganBorrowDate = beganBorrowDate; }

    public LocalDateTime getBorrowStartAt() { return borrowStartAt; }
    public void setBorrowStartAt(LocalDateTime borrowStartAt) { this.borrowStartAt = borrowStartAt; }

    public LocalDateTime getBorrowEndAt() { return borrowEndAt; }
    public void setBorrowEndAt(LocalDateTime borrowEndAt) { this.borrowEndAt = borrowEndAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public OfferStatus getStatus() { return status; }
    public void setStatus(OfferStatus status) { this.status = status; }

    @Override
    public String toString() {
        return "Offer " + id + " on " + listingTitle + " by @" + buyerUsername + " (" + status + ")";
    }
}
