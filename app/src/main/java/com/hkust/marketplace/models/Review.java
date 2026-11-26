package com.hkust.marketplace.models;

import java.time.LocalDateTime;

public class Review {
    private String id;
    /* 3.8.3 The deal the review belongs to, nullable because a review is possible without one and
     * the seeded review predates every deal. */
    private String dealId;
    /* 9.3.12 The two accounts, while they exist; the usernames beside them are what a screen prints
     * and what still reads after an account is gone (BR-27). */
    private String sellerId;
    private String sellerUsername;
    private String buyerId;
    private String buyerUsername;
    private String listingTitle;
    private int rating; // 1-5
    private String comment;
    private String sellerReply;
    private boolean flagged;
    private String flagReason;
    private boolean hidden; // admin can hide
    /* 1.1.5 / BR-28 Why a review was hidden, by whom and when: hiding must be attributable, and the
     * reason is required. */
    private String hiddenReason;
    private LocalDateTime hiddenAt;
    private String hiddenBy;
    private LocalDateTime createdAt;

    public Review() {
        this.createdAt = LocalDateTime.now();
        this.hidden = false;
    }

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSellerId() { return sellerId; }
    public void setSellerId(String sellerId) { this.sellerId = sellerId; }

    public String getSellerUsername() { return sellerUsername; }
    public void setSellerUsername(String sellerUsername) { this.sellerUsername = sellerUsername; }

    public String getBuyerId() { return buyerId; }
    public void setBuyerId(String buyerId) { this.buyerId = buyerId; }

    public String getBuyerUsername() { return buyerUsername; }
    public void setBuyerUsername(String buyerUsername) { this.buyerUsername = buyerUsername; }

    public String getDealId() { return dealId; }
    public void setDealId(String dealId) { this.dealId = dealId; }

    public String getListingTitle() { return listingTitle; }
    public void setListingTitle(String listingTitle) { this.listingTitle = listingTitle; }

    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }

    /* 2.3.2 Every screen prints a score the same way, so the form belongs with the score rather
     * than with whichever screen happens to draw it: filled stars for the score, hollow ones for
     * what is missing, and a score outside 1-5 drawn as the nearest end instead of throwing. */
    /**
     * The score as five characters, filled for the stars given and hollow for the rest.
     *
     * @return five characters, never null
     */
    public String getStars() {
        return stars(rating);
    }

    /**
     * The same form for a score that is not attached to a review, such as a seller's average
     * rounded for a line of text.
     *
     * @param score the score to draw; anything outside 0-5 is clamped, because a half-filled star
     *              is not drawn anywhere
     * @return five characters, never null
     */
    public static String stars(int score) {
        int filled = Math.max(0, Math.min(5, score));
        return "★".repeat(filled) + "☆".repeat(5 - filled);
    }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public String getSellerReply() { return sellerReply; }
    public void setSellerReply(String sellerReply) { this.sellerReply = sellerReply; }

    public boolean isFlagged() { return flagged; }
    public void setFlagged(boolean flagged) { this.flagged = flagged; }

    public String getFlagReason() { return flagReason; }
    public void setFlagReason(String flagReason) { this.flagReason = flagReason; }

    public boolean isHidden() { return hidden; }
    public void setHidden(boolean hidden) { this.hidden = hidden; }

    public String getHiddenReason() { return hiddenReason; }
    public void setHiddenReason(String hiddenReason) { this.hiddenReason = hiddenReason; }

    public LocalDateTime getHiddenAt() { return hiddenAt; }
    public void setHiddenAt(LocalDateTime hiddenAt) { this.hiddenAt = hiddenAt; }

    public String getHiddenBy() { return hiddenBy; }
    public void setHiddenBy(String hiddenBy) { this.hiddenBy = hiddenBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
