package com.hkust.marketplace.repository;

import com.hkust.marketplace.models.Offer;

import java.util.List;
import java.util.Optional;

/**
 * Access to offers: a buyer's price offer, borrow request or claim on one listing.
 *
 * <p>The takedown of a listing has to close its open offers (BR-23), the deletion of an account is
 * refused while an open offer exists (3.3.9), and the detail view of a listing lists the offers it
 * received (3.7.4). All three are reads or plain writes here; the decision belongs to the service.
 */
public interface OfferRepository {

    /** Every offer, in no particular order. */
    List<Offer> getAllOffers();

    /** Every offer on one listing, whatever its state. */
    List<Offer> getOffersForListing(String listingId);

    /**
     * The offers on one listing that still wait on somebody, which is the set a takedown declines
     * (BR-23): PENDING and COUNTERED.
     */
    List<Offer> getOpenOffersForListing(String listingId);

    /** Every offer one account takes part in, on either side (3.3.9). */
    List<Offer> getOffersForUserId(String userId);

    /** Finds one offer. */
    Optional<Offer> findById(String id);

    /** Stores a new offer, assigning its identifier when absent. */
    void insert(Offer offer);

    /** Writes back an offer, which is how a takedown turns its state. */
    void update(Offer offer);

    /**
     * Deletes every offer one account takes part in, on either side.
     *
     * <p>BR-27 removes a deleted account's offers, which is the one place an offer is dropped: a
     * takedown only turns its state, because the trading record outlives the listing.
     *
     * @param userId the identifier of the account being deleted
     */
    void removeForUserId(String userId);
}
