package com.hkust.marketplace.models;

import java.time.LocalDateTime;

/**
 * One transition of a deal's status, as the record of 3.5 shows it (3.5.5 / 9.12).
 *
 * <p>A {@link Deal} carries only the status it holds now. The record of 3.5 has to print every state
 * the trade passed through with the time it began, so each change is kept as a row of its own and
 * the rows of one deal, read in time order, are the life of that trade.
 *
 * <p>Rows are appended and never rewritten: a transition is a fact about the past, and a table that
 * can be edited is not a history.
 *
 * <p>{@link #actorUsername} is the account that caused the change when a signed-in flow did it. It
 * is null for a step no account performed — the seeded trades were struck before anyone signed in,
 * and a takedown of a listing cancels a deal without anybody acting on the deal itself.
 */
public class DealStatusChange {

    private String id;
    private String dealId;
    private DealStatus status;
    private LocalDateTime changedAt;
    private String actorUsername;

    public DealStatusChange() {
        this.changedAt = LocalDateTime.now();
    }

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getDealId() { return dealId; }
    public void setDealId(String dealId) { this.dealId = dealId; }

    public DealStatus getStatus() { return status; }
    public void setStatus(DealStatus status) { this.status = status; }

    public LocalDateTime getChangedAt() { return changedAt; }
    public void setChangedAt(LocalDateTime changedAt) { this.changedAt = changedAt; }

    public String getActorUsername() { return actorUsername; }
    public void setActorUsername(String actorUsername) { this.actorUsername = actorUsername; }

    /** Wording the screens print; the constant name itself is not for display. */
    public String getStatusDisplay() {
        return status == null ? "-" : status.getLabel();
    }
}
