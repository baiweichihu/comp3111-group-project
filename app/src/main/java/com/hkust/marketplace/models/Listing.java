package com.hkust.marketplace.models;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * One listing, as the listings table stores it, with its photos.
 *
 * <p>The row keeps an identifier and a username for its seller: records point at the identifier,
 * and screens print the username (9.3.12). Photos are paths in the listing_photos table, removed
 * with the listing by the foreign key; the model carries them because a card shows the first one.
 *
 * <p>Reads and writes go through {@code ListingRepository}. The rules that decide what a listing
 * must contain, when it may go live, and what a takedown does to the offers, deals and reports that
 * depend on it are in {@code ListingService}.
 */
public class Listing {
    private String id;
    private String title;
    private String description;
    private String category;
    private ListingType type;
    private ListingStatus status;
    private String condition;          // New / Like New / Used / For Parts
    private Double price;              // Only for SELL
    private Integer lendingDays;       // Only for LEND
    private String meetupLocation;
    /* 9.3.12 The owner, while that account exists. The two text fields after it are what a screen
     * prints and what still reads after the account is gone (BR-27). */
    private String sellerId;
    private String sellerUsername;
    private String sellerFullName;
    private LocalDateTime postedAt;
    private LocalDateTime reviewedAt;
    /* 1.1.4 Administrator who approved or rejected the submission (UC-A1 step 4.1.10). */
    private String reviewedBy;
    private String rejectionReason;
    /* 1.1.1 / BR-19 Why a live listing was taken down, kept apart from the rejection reason: a
     * rejection says why a submission never went live, a removal says why a live listing is gone,
     * and approving a resubmission does not clear the first. */
    private String removedReason;
    private LocalDateTime removedAt;
    private String removedBy;
    /* 1.1.3 / BR-22 Set when an administrator posts a listing on a seller's behalf, so the origin of
     * the listing is attributable. */
    private boolean createdByAdmin;
    private String createdBy;
    private int viewCount;
    /* BR-21 At most six photo paths in display order; the repository keeps them in listing_photos
     * and an edit replaces the whole set. */
    private List<String> photoPaths = new ArrayList<>();

    public Listing() {
        this.postedAt = LocalDateTime.now();
        this.status = ListingStatus.PENDING_REVIEW;
        this.viewCount = 0;
    }

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public ListingType getType() { return type; }
    public void setType(ListingType type) { this.type = type; }

    public ListingStatus getStatus() { return status; }
    public void setStatus(ListingStatus status) { this.status = status; }

    public String getCondition() { return condition; }
    public void setCondition(String condition) { this.condition = condition; }

    public Double getPrice() { return price; }
    public void setPrice(Double price) { this.price = price; }

    public Integer getLendingDays() { return lendingDays; }
    public void setLendingDays(Integer lendingDays) { this.lendingDays = lendingDays; }

    public String getMeetupLocation() { return meetupLocation; }
    public void setMeetupLocation(String meetupLocation) { this.meetupLocation = meetupLocation; }

    public String getSellerId() { return sellerId; }
    public void setSellerId(String sellerId) { this.sellerId = sellerId; }

    public String getSellerUsername() { return sellerUsername; }
    public void setSellerUsername(String sellerUsername) { this.sellerUsername = sellerUsername; }

    public String getSellerFullName() { return sellerFullName; }
    public void setSellerFullName(String sellerFullName) { this.sellerFullName = sellerFullName; }

    public LocalDateTime getPostedAt() { return postedAt; }
    public void setPostedAt(LocalDateTime postedAt) { this.postedAt = postedAt; }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }

    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    public String getRemovedReason() { return removedReason; }
    public void setRemovedReason(String removedReason) { this.removedReason = removedReason; }

    public LocalDateTime getRemovedAt() { return removedAt; }
    public void setRemovedAt(LocalDateTime removedAt) { this.removedAt = removedAt; }

    public String getRemovedBy() { return removedBy; }
    public void setRemovedBy(String removedBy) { this.removedBy = removedBy; }

    public boolean isCreatedByAdmin() { return createdByAdmin; }
    public void setCreatedByAdmin(boolean createdByAdmin) { this.createdByAdmin = createdByAdmin; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public int getViewCount() { return viewCount; }
    public void setViewCount(int viewCount) { this.viewCount = viewCount; }

    public List<String> getPhotoPaths() { return photoPaths; }
    public void setPhotoPaths(List<String> photoPaths) { this.photoPaths = photoPaths; }

    public String getPriceDisplay() {
        if (type == ListingType.SELL && price != null) {
            return String.format("HK$ %.0f", price);
        } else if (type == ListingType.LEND) {
            return "Borrow";
        } else {
            return "Free";
        }
    }

    /* 3.3.3 ListingType.getLabel() is the short word the filters show ("Sell"); screens read better
     * with the longer phrase, so the wording stays here rather than in the enumeration. */
    public String getTypeDisplay() {
        if (type == null) {
            return "-";
        }
        return switch (type) {
            case SELL -> "For Sale";
            case LEND -> "For Lending";
            case GIVEAWAY -> "Giveaway";
        };
    }

    public String getStatusDisplay() {
        return status == null ? "-" : status.getLabel();
    }
}
