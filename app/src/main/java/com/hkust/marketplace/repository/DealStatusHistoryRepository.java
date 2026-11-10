package com.hkust.marketplace.repository;

import com.hkust.marketplace.models.DealStatusChange;

import java.util.List;

/**
 * Access to {@code deal_status_history} (9.4.1 / 9.12).
 *
 * <p>Append only, like {@link AuditRepository}: a transition records what happened, so there is no
 * update and no delete, and the sequence of rows of one deal is the order things happened in.
 *
 * <p>Only one read is offered — the transitions of a single deal — because that is the only one a
 * screen makes (3.5.5). A read across deals would exist to be unused, and adding it later costs one
 * method rather than leaving a second caller to be kept in step.
 */
public interface DealStatusHistoryRepository {

    /**
     * The transitions of one deal, oldest first.
     *
     * @param dealId the deal, may be null
     * @return the transitions; empty when the deal has none or no id was given
     */
    List<DealStatusChange> getForDealId(String dealId);

    /** Appends one transition, assigning its identifier when absent. */
    void insert(DealStatusChange change);
}
