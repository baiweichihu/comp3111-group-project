package com.hkust.marketplace.models;

import java.time.LocalDateTime;

/**
 * The private conversation one buyer and one seller keep about one listing.
 *
 * <p>There is one thread per buyer per listing. Messages are stored separately and are never
 * removed: the brief requires the history to stay searchable.
 */
public class ChatThread {

    private String id;
    private String listingId;
    private String listingTitle;
    private String buyerId;
    private String buyerUsername;
    private String sellerId;
    private String sellerUsername;
    private LocalDateTime createdAt;

    public ChatThread() {
        this.createdAt = LocalDateTime.now();
    }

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

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
