package com.hkust.marketplace.repository;

import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.ListingType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Access to completed trades (9.4.1).
 *
 * <p>A deal is written once an offer is accepted and is never deleted: BR-27 keeps the trade record
 * after either account is gone, and a takedown only turns its status to CANCELLED (BR-23). There is
 * therefore no removal method here.
 */
public interface DealRepository {

    /** Every deal, which is the page of 3.5. */
    List<Deal> getAllDeals();

    /** The deals one account bought (9.4.8). */
    List<Deal> getDealsForBuyerId(String buyerId);

    /** Every deal one account took part in, on either side (3.3.4). */
    List<Deal> getDealsForUserId(String userId);

    /**
     * Every deal struck on one listing.
     *
     * <p>A takedown cancels the ones still in progress and has to reach their buyers to tell them
     * (BR-23), and the listing detail of 3.7.4 lists the deals the item went through.
     *
     * @param listingId the listing, may be null
     */
    List<Deal> getDealsForListingId(String listingId);

    /**
     * How many deals one account finished, on either side; the count the user list shows (3.3.2).
     *
     * <p>Finished means COMPLETED. The in-memory store compared the free string "Accepted" (6.1).
     */
    long countFinishedDealsForUserId(String userId);

    /**
     * The multi-condition filter of 3.5 (1.2.15). Every argument is optional and combined with AND.
     *
     * @param type     the listing type of the traded item, or null for any
     * @param status   the deal status, or null for any
     * @param buyerId  the buying account, or null for any
     * @param sellerId the selling account, or null for any
     * @param from     earliest start date, inclusive; null for unbounded
     * @param to       latest start date, inclusive; null for unbounded
     * @param keyword  text that must appear in the item title, ignoring case; null for any
     */
    List<Deal> getDealsFiltered(ListingType type, DealStatus status, String buyerId, String sellerId,
                                LocalDate from, LocalDate to, String keyword);

    /** Finds one deal. */
    Optional<Deal> findById(String id);

    /** Stores a new deal, assigning its identifier when absent. */
    void insert(Deal deal);

    /** Writes back a deal, which is how a completion or a takedown records its outcome. */
    void update(Deal deal);
}
