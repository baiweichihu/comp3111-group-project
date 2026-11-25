package com.hkust.marketplace.repository;

import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;

import java.util.List;
import java.util.Optional;

/**
 * Access to listings and their photos (9.4.1).
 *
 * <p>Photos are part of this aggregate rather than an aggregate of their own: a photo has no
 * identity outside its listing, and the two are always written together. Every method that returns a
 * listing therefore returns it with its photo paths filled in.
 *
 * <p>Nothing here decides whether a listing may be approved, edited or taken down (9.4.2). Those
 * calls read the current status, apply a rule and write the result, and they belong to the service
 * layer.
 */
public interface ListingRepository {

    /** Every listing in every status. */
    List<Listing> getAllListings();

    /** Listings a buyer may see: status LIVE. */
    List<Listing> getLiveListings();

    /** Listings waiting for review, which is the queue of 3.2. */
    List<Listing> getPendingListings();

    /**
     * The listings one account owns, in any status (9.4.8).
     *
     * @param sellerId the identifier of the owning account, not its username
     */
    List<Listing> getListingsBySellerId(String sellerId);

    /**
     * How many listings one account owns in one status.
     *
     * @param sellerId the identifier of the owning account
     * @param status   the status to count; null counts every status
     */
    long countListingsBySellerId(String sellerId, ListingStatus status);

    /**
     * The multi-condition filter of 3.7 (1.2.5). Every argument is optional and the conditions are
     * combined with AND.
     *
     * @param status   the status to keep, or null for any
     * @param type     the listing type to keep, or null for any
     * @param category the category to keep, or null for any
     * @param sellerId the owner to keep, or null for any
     * @param keyword  text that must appear in the title or the description, ignoring case; null or
     *                 blank for any
     */
    List<Listing> getListingsFiltered(ListingStatus status, ListingType type, String category,
                                      String sellerId, String keyword);

    /** Finds one listing with its photos. */
    Optional<Listing> findById(String id);

    /** Stores a new listing and its photos, assigning an identifier and photo order if absent. */
    void insert(Listing listing);

    /** Writes back a listing and replaces its photos with the ones it now carries. */
    void update(Listing listing);

    /** Deletes a listing for good; its photos go with it through the foreign key (9.3.3). */
    void removeById(String id);

    /** Adds one to the view counter of a listing (1.2.9). */
    void incrementViewCount(String id);

    /**
     * Changes a listing's status only while it still holds the expected one.
     *
     * <p>Two buyers can try to claim the same giveaway at once. The update itself is the check:
     * the second writer matches no row, so only the first claim is kept.
     *
     * @param listingId the listing
     * @param expected  the status the row must still have
     * @param next      the status to store
     * @return true when this call changed the row
     */
    boolean changeStatusIf(String listingId, ListingStatus expected, ListingStatus next);
}
