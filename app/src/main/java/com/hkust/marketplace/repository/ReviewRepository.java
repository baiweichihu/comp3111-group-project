package com.hkust.marketplace.repository;

import com.hkust.marketplace.models.Review;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Access to reviews a buyer wrote about a seller (9.4.1).
 *
 * <p>Two reads look almost the same and must not be merged: {@link #getReviewsForSellerId(String)}
 * drops hidden reviews, because that is what the seller's own page shows (BR-28), while
 * {@link #getReviewsReceivedBySellerId(String)} keeps them, because the administrator has to see
 * what was hidden and why (3.8.1). Which one a screen calls is a rule, so it is stated in the name
 * the screen calls.
 */
public interface ReviewRepository {

    /** Every review, hidden ones included; the list of 3.8. */
    List<Review> getAllReviews();

    /** The reviews a seller's page shows: everything except the hidden ones. */
    List<Review> getReviewsForSellerId(String sellerId);

    /** The reviews a seller received, hidden ones included (1.2.14 / BR-28). */
    List<Review> getReviewsReceivedBySellerId(String sellerId);

    /** The reviews an account wrote as a buyer (3.3.4). */
    List<Review> getReviewsWrittenByBuyerId(String buyerId);

    /* 3.5.5 The review a deal carries, for the record the All Deals screen opens. A list rather than an
     * Optional: deal_id has no unique index, so a second review must not be dropped silently. Hidden
     * reviews are included, which is the same reading as receivedBySeller (BR-28); the hidden = 0 of
     * getReviewsForSellerId belongs to the seller pages and not here. */
    List<Review> getReviewsForDealId(String dealId);

    /**
     * The multi-condition filter of 3.8 (1.2.12). Every argument is optional and combined with AND;
     * hidden reviews are included.
     *
     * @param sellerId the seller, or null for any
     * @param buyerId  the buyer, or null for any
     * @param rating   the exact star count, or null for any
     * @param from     earliest review date, inclusive; null for unbounded
     * @param to       latest review date, inclusive; null for unbounded
     */
    List<Review> getReviewsFiltered(String sellerId, String buyerId, Integer rating,
                                    LocalDate from, LocalDate to);

    /** Finds one review, hidden or not (1.2.10). */
    Optional<Review> findById(String id);

    /** Stores a new review, assigning its identifier when absent. */
    void insert(Review review);

    /** Writes back a review, which is how hiding and restoring record their reason (BR-28). */
    void update(Review review);
}
