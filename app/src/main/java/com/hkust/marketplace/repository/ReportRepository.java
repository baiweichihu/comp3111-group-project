package com.hkust.marketplace.repository;

import com.hkust.marketplace.models.ListingReport;

import java.util.List;
import java.util.Optional;

/**
 * Access to buyers' reports about listings (9.4.1).
 *
 * <p>Reports are never deleted: a dismissed one is kept so that the history of a listing shows what
 * was already decided (3.9.3), and taking the listing down marks them actioned rather than removing
 * them (BR-29). There is therefore no removal method here.
 */
public interface ReportRepository {

    /** The reports still waiting for a decision, oldest first — the queue of 3.9.2. */
    List<ListingReport> getOpenReports();

    /** Every report about one listing, in any state (3.9.3). */
    List<ListingReport> getReportsForListing(String listingId);

    /** How many reports are still open; the badge of 3.9.8. */
    long countOpenReports();

    /** How many reports about one listing are still open (3.9.2). */
    long countOpenReportsForListing(String listingId);

    /**
     * Tells whether this buyer already has an open report about this listing, which BR-13 forbids a
     * second of.
     *
     * <p>The service asks before writing so that the buyer reads a sentence instead of a constraint
     * error; a partial unique index holds when two submissions arrive at once.
     */
    boolean hasOpenReport(String buyerId, String listingId);

    /** Finds one report. */
    Optional<ListingReport> findById(String id);

    /** Stores a new report, assigning its identifier when absent. */
    void insert(ListingReport report);

    /** Writes back a report, which is how a dismissal or a takedown records its outcome. */
    void update(ListingReport report);
}
