package com.hkust.marketplace.validation;

import java.util.Optional;

/**
 * The one rule about written reasons (BR-19): a rejection of a listing, a takedown of a listing and
 * a hiding of a review each need a reason that is not empty once trimmed and is at most
 * {@value #MAX_LENGTH} characters.
 *
 * <p>The reason is what the affected user reads, which is why it is required rather than optional:
 * an action with no stated ground cannot be answered. Approving a listing, restoring a review and
 * dismissing a report need no reason, so those callers do not use this class at all.
 *
 * <p>The class is stateless and cannot be instantiated.
 */
public final class ReasonValidator {

    /** Longest accepted reason, in characters (BR-19). */
    public static final int MAX_LENGTH = 500;

    private ReasonValidator() {
        // Utility class: no instances.
    }

    /**
     * Checks one written reason.
     *
     * @param reason the text typed in the dialog, may be null
     * @return the message for the dialog, or empty when the reason is acceptable
     */
    public static Optional<String> validate(String reason) {
        String trimmed = reason == null ? "" : reason.trim();
        if (trimmed.isEmpty()) {
            return Optional.of("A reason is required.");
        }
        if (trimmed.length() > MAX_LENGTH) {
            return Optional.of("The reason must be at most " + MAX_LENGTH + " characters.");
        }
        return Optional.empty();
    }
}
