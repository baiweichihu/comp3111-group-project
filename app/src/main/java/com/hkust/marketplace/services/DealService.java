package com.hkust.marketplace.services;

import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.repository.DealRepository;

import java.util.List;
import java.util.Optional;

/**
 * Read access to the trading record (3.3.4, 3.5, 3.7.4).
 *
 * <p>A deal is written by the buyer's and the seller's flows — accepting an offer, confirming a
 * handover, undoing one — and none of those screens exists in this round, so this service holds
 * only the reads the admin portal performs: the deals of one account, the deals struck on one
 * listing, and the number of finished ones that the user list of 3.3 prints.
 *
 * <p>It exists so that a controller never reaches a repository directly: the layer boundary of
 * 4.1 is what keeps the screens free of SQL and keeps the reads testable without JavaFX.
 *
 * <p>The class holds no state beyond the repository and no rule of its own: every method here is a
 * query, and a refusal cannot arise. When the buyer flows land, the writes — and the state machine
 * they must respect (BR-8 to BR-11) — belong in this class.
 */
public final class DealService {

    private final DealRepository deals;

    /**
     * @param deals the store this service reads; never null
     */
    public DealService(DealRepository deals) {
        this.deals = deals;
    }

    /** Every deal, newest first; the record of 3.5. */
    public List<Deal> allDeals() {
        return deals.getAllDeals();
    }

    /**
     * The deals one account took part in, on either side.
     *
     * @param userId the identifier of the account, not its username
     */
    public List<Deal> forUser(String userId) {
        return deals.getDealsForUserId(userId);
    }

    /**
     * The deals struck on one listing (3.7.4).
     *
     * @param listingId the listing, may be null
     */
    public List<Deal> forListing(String listingId) {
        return deals.getDealsForListingId(listingId);
    }

    /**
     * How many deals one account finished, as buyer or as seller; printed on the user list (3.3.2).
     *
     * @param userId the identifier of the account
     */
    public long countFinishedForUser(String userId) {
        return deals.countFinishedDealsForUserId(userId);
    }

    /**
     * Finds one deal.
     *
     * @param dealId the deal, may be null
     * @return the deal, or empty when there is none
     */
    public Optional<Deal> find(String dealId) {
        if (dealId == null) {
            return Optional.empty();
        }
        return deals.findById(dealId);
    }
}
