package com.hkust.marketplace.services;

import java.util.List;

/**
 * What a service answers to a request that may be refused.
 *
 * <p>A refusal is an ordinary outcome, not an exception: the administrator clicks an action that
 * does not apply to the record's state (BR-20), or types a value the form rules reject, and the
 * screen has to say which state the record is in and change nothing. Making that a value keeps the
 * controller a plain sequence of "if refused, show the message".
 *
 * <p>Most refusals carry one sentence. The few that can list several reasons at once — the records
 * that block a permanent deletion (BR-27) — carry all of them, so the screen can print one line per
 * blocker instead of only the first.
 *
 * <p>The class is immutable.
 */
public final class ServiceResult {

    private static final ServiceResult OK = new ServiceResult(List.of());

    private final List<String> messages;

    private ServiceResult(List<String> messages) {
        this.messages = List.copyOf(messages);
    }

    /** The request was carried out. */
    public static ServiceResult ok() {
        return OK;
    }

    /**
     * The request was refused for one reason.
     *
     * @param message the sentence to show, naming the state that blocked the action
     */
    public static ServiceResult refused(String message) {
        return new ServiceResult(List.of(message));
    }

    /**
     * The request was refused for several reasons, all of which hold.
     *
     * @param messages the sentences to show, in the order the checks ran; must not be empty
     */
    public static ServiceResult refused(List<String> messages) {
        if (messages == null || messages.isEmpty()) {
            throw new IllegalArgumentException("A refusal needs at least one reason.");
        }
        return new ServiceResult(messages);
    }

    /** Tells whether the request was carried out. */
    public boolean isSuccess() {
        return messages.isEmpty();
    }

    /**
     * The reasons for the refusal.
     *
     * @return every reason, in the order the checks ran; empty when the request succeeded
     */
    public List<String> getMessages() {
        return messages;
    }

    /**
     * The first reason, for a screen that has room for one line.
     *
     * @return the first reason, or {@code null} when the request succeeded
     */
    public String getMessage() {
        return messages.isEmpty() ? null : messages.get(0);
    }
}
