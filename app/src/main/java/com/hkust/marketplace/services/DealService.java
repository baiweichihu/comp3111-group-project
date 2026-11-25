package com.hkust.marketplace.services;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.DealStatusChange;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.repository.DealRepository;
import com.hkust.marketplace.repository.DealStatusHistoryRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Read access to the trading record (3.3.4, 3.5, 3.7.4), and the one write that keeps its history
 * (9.12).
 *
 * <p>A deal is created by the buyer's and the seller's flows — accepting an offer, confirming a
 * handover, undoing one — and none of those screens exists in this round, so the reads here are the
 * ones the admin portal performs: the deals of one account, the deals struck on one listing, the
 * number of finished ones that the user list of 3.3 prints, and the states one deal passed through
 * that 3.5.5 prints.
 *
 * <p>{@link #recordStatus} is the only writer that touches both a deal and its history, which is why
 * it lives here rather than in a controller: the two rows must move together, and 9.5.9 puts a
 * cross-table write inside one transaction. When the buyer flows land they call this method instead
 * of writing a status themselves, so that no route can change a status without leaving a transition
 * behind.
 *
 * <p>It exists so that a controller never reaches a repository directly: the layer boundary of
 * 4.1 is what keeps the screens free of SQL and keeps the reads testable without JavaFX. No JavaFX
 * type appears here (9.5.10).
 */
public final class DealService {

    private final Database database;
    private final DealRepository deals;
    private final DealStatusHistoryRepository history;

    /**
     * @param database the database the two writes of {@link #recordStatus} run in
     * @param deals    the trading record
     * @param history  the transitions of that record (9.12)
     */
    public DealService(Database database, DealRepository deals, DealStatusHistoryRepository history) {
        this.database = Objects.requireNonNull(database, "database");
        this.deals = Objects.requireNonNull(deals, "deals");
        this.history = Objects.requireNonNull(history, "history");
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

    /* 3.5.3 The screens filter through this method rather than through the repository, so that the
     * layer boundary of 4.1 holds and the conditions stay testable without JavaFX. Every argument is
     * optional: a null means "any", and buyerId / sellerId are account identifiers, not usernames —
     * the controller turns what the user typed into an id first. There is no refusal branch, since a
     * combination that matches nothing is an empty list rather than an error (UC-A3 3.1.2). */
    public List<Deal> filtered(ListingType type, DealStatus status, String buyerId, String sellerId,
                               LocalDate from, LocalDate to, String keyword) {
        return deals.getDealsFiltered(type, status, buyerId, sellerId, from, to, keyword);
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

    /**
     * The states one deal passed through, oldest first (3.5.5).
     *
     * @param dealId the deal, may be null
     * @return the transitions; empty when the deal has none or no id was given
     */
    public List<DealStatusChange> historyFor(String dealId) {
        return history.getForDealId(dealId);
    }

    /* 2.2.1 Not an administrator action: whichever trade flow moves a deal decides who may, so the
     * guard does not belong here. */
    /**
     * Moves one deal to a new status and appends the transition, in one transaction (9.5.9).
     *
     * <p>The deal row and the history row are written together: a status that changed without a
     * transition would leave the record of 3.5 claiming a state the trade never visibly reached, and
     * a transition without the status change would claim one it never reached at all.
     *
     * <p>Two cases are not transitions and write nothing. Reporting the status the deal already
     * holds is a no-op, because a flow that confirms a handover twice must not add a second row for
     * it. A deal that has no row at all is a programming error rather than a user-facing refusal,
     * and is reported as such — the screens of the round cannot create or lose a deal.
     *
     * <p>{@link Deal#getCompletedAt()} is stamped when the new status closes the trade and no time is
     * stored yet, so the record of 3.5 can print when it ended. The opening transition of a new deal
     * has no method here: deals are created by flows that do not exist yet, and whoever inserts one
     * writes its {@code IN_PROGRESS} row at the same time.
     *
     * @param dealId        the deal to move; must name a stored deal
     * @param status        the status it moves to; not null
     * @param actorUsername the account causing the change, may be null when no account did
     * @throws IllegalArgumentException if no deal carries that identifier
     */
    public void recordStatus(String dealId, DealStatus status, String actorUsername) {
        Objects.requireNonNull(status, "status");
        database.inTransaction(connection -> {
            Deal deal = deals.findById(dealId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "No deal with id " + dealId + " to change."));
            if (deal.getStatus() == status) {
                return;
            }
            deal.setStatus(status);
            if (closesTheTrade(status) && deal.getCompletedAt() == null) {
                deal.setCompletedAt(LocalDateTime.now());
            }
            deals.update(deal);

            DealStatusChange change = new DealStatusChange();
            change.setDealId(deal.getId());
            change.setStatus(status);
            change.setActorUsername(actorUsername);
            history.insert(change);
        });
    }

    /* The two states that end a trade, as opposed to the two that describe one still going on. */
    private static boolean closesTheTrade(DealStatus status) {
        return status == DealStatus.COMPLETED || status == DealStatus.RETURNED;
    }
}
