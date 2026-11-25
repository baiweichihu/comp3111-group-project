package com.hkust.marketplace.models;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One completed trade: a listing that a buyer took, on whatever terms.
 *
 * <p>{@link #status} is a {@link DealStatus} rather than free text (1.1.10), which is what makes the
 * status filter of 3.5 writable and keeps a misspelt state out of the database.
 *
 * <p>{@link #buyerId} and {@link #sellerId} tie the deal to the accounts that traded while those
 * accounts exist; {@link #buyerUsername} and {@link #sellerUsername} are what a screen prints and
 * what still reads after an account is deleted (9.3.12 / BR-27).
 */
public class Deal {
    private String id;
    private String listingId;
    private String listingTitle;
    private String buyerId;
    private String buyerUsername;
    private String sellerId;
    private String sellerUsername;
    private ListingType dealType;
    private DealStatus status;
    private Double offerPrice;
    private LocalDate borrowStart;
    private LocalDate borrowEnd;
    /** Instant the borrowed item is due back. Null for a sale or a giveaway. */
    private LocalDateTime returnDueAt;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private boolean rated;

    public Deal() {
        this.createdAt = LocalDateTime.now();
        this.status = DealStatus.IN_PROGRESS;
        this.rated = false;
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

    public ListingType getDealType() { return dealType; }
    public void setDealType(ListingType dealType) { this.dealType = dealType; }

    public DealStatus getStatus() { return status; }
    public void setStatus(DealStatus status) { this.status = status; }

    public Double getOfferPrice() { return offerPrice; }
    public void setOfferPrice(Double offerPrice) { this.offerPrice = offerPrice; }

    public LocalDate getBorrowStart() { return borrowStart; }
    public void setBorrowStart(LocalDate borrowStart) { this.borrowStart = borrowStart; }

    public LocalDate getBorrowEnd() { return borrowEnd; }
    public void setBorrowEnd(LocalDate borrowEnd) { this.borrowEnd = borrowEnd; }

    public LocalDateTime getReturnDueAt() { return returnDueAt; }
    public void setReturnDueAt(LocalDateTime returnDueAt) { this.returnDueAt = returnDueAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public boolean isRated() { return rated; }
    public void setRated(boolean rated) { this.rated = rated; }

    /** Wording the screens print; the constant name itself is not for display. */
    public String getStatusDisplay() {
        return status == null ? "-" : status.getLabel();
    }
}
