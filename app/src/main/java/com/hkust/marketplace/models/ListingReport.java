package com.hkust.marketplace.models;

import java.time.LocalDateTime;

/**
 * One buyer's complaint about one listing (1.1.6).
 *
 * <p>The listing title and the seller's username are copied onto the report rather than looked up
 * through the listing. A report outlives the listing it names — taking the listing down is one of the
 * two ways a report is closed, and the queue of 3.9.2 still has to show what the complaint was about
 * afterwards.
 *
 * <p>{@link #status} moves from {@link ListingReportStatus#OPEN} in exactly two directions, both of
 * which record who decided and when: dismissing leaves the listing alone, taking it down marks the
 * report as actioned.
 *
 * <p>BR-13 lets a buyer hold one open report per listing. That rule is enforced twice: the service
 * checks first so the buyer gets a sentence, and a partial unique index in the database holds when
 * the same buyer submits twice at once.
 */
public class ListingReport {

    private String id;
    private String listingId;
    private String listingTitle;
    private String sellerId;
    private String sellerUsername;
    /** Not null: it is the key BR-13 counts on, so it has to be there to be compared. */
    private String buyerId;
    private String buyerUsername;
    private String reason;
    private ListingReportStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
    private String handledBy;

    public ListingReport() {
        this.createdAt = LocalDateTime.now();
        this.status = ListingReportStatus.OPEN;
    }

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getListingId() { return listingId; }
    public void setListingId(String listingId) { this.listingId = listingId; }

    public String getListingTitle() { return listingTitle; }
    public void setListingTitle(String listingTitle) { this.listingTitle = listingTitle; }

    public String getSellerId() { return sellerId; }
    public void setSellerId(String sellerId) { this.sellerId = sellerId; }

    public String getSellerUsername() { return sellerUsername; }
    public void setSellerUsername(String sellerUsername) { this.sellerUsername = sellerUsername; }

    public String getBuyerId() { return buyerId; }
    public void setBuyerId(String buyerId) { this.buyerId = buyerId; }

    public String getBuyerUsername() { return buyerUsername; }
    public void setBuyerUsername(String buyerUsername) { this.buyerUsername = buyerUsername; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public ListingReportStatus getStatus() { return status; }
    public void setStatus(ListingReportStatus status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getHandledAt() { return handledAt; }
    public void setHandledAt(LocalDateTime handledAt) { this.handledAt = handledAt; }

    public String getHandledBy() { return handledBy; }
    public void setHandledBy(String handledBy) { this.handledBy = handledBy; }

    /** Wording the screens print; the constant name itself is not for display. */
    public String getStatusDisplay() {
        return status == null ? "-" : status.getLabel();
    }
}
