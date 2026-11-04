package com.hkust.marketplace.models;

import java.time.LocalDateTime;

/**
 * One recorded administrative action that leaves no trace in the record it acts on.
 *
 * <p>Two admin flows need this. A permanent deletion removes the account row itself, so the
 * account can no longer say who removed it or when (UC-A2 step 8.4.4, BR-27). The same shape
 * serves any later decision that has to be attributable after the fact.
 *
 * <p>An entry is append-only: nothing in the application edits or removes one, so the sequence of
 * entries is the history of who did what. {@link #action} holds the wording of the action rather
 * than a free sentence, which keeps the set of recorded actions closed; {@link #detail} carries
 * the one-off facts, such as what was kept.
 */
public class AuditEntry {

    /** Action recorded when an administrator deletes an account permanently (BR-27). */
    public static final String ACCOUNT_DELETED = "Account deleted";

    private String id;
    private String action;
    /** The record the action was performed on: a username, a listing id, a review id. */
    private String target;
    /** The administrator who performed it, so the action is attributable. */
    private String actorUsername;
    private String detail;
    private LocalDateTime timestamp;

    public AuditEntry() {
        this.timestamp = LocalDateTime.now();
    }

    /**
     * Creates an entry stamped at the moment it is built.
     *
     * @param action        one of the constants of this class, such as {@link #ACCOUNT_DELETED}
     * @param target        the record acted on
     * @param actorUsername the administrator who acted
     * @param detail        what changed, in one line; may be null
     */
    public AuditEntry(String action, String target, String actorUsername, String detail) {
        this();
        this.action = action;
        this.target = target;
        this.actorUsername = actorUsername;
        this.detail = detail;
    }

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getTarget() { return target; }
    public void setTarget(String target) { this.target = target; }

    public String getActorUsername() { return actorUsername; }
    public void setActorUsername(String actorUsername) { this.actorUsername = actorUsername; }

    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    @Override
    public String toString() {
        return timestamp + " " + actorUsername + " " + action + " " + target;
    }
}
