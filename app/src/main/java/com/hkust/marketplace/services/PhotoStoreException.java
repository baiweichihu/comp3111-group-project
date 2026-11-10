package com.hkust.marketplace.services;

/**
 * Raised when a photo cannot be stored, read or removed (9.11).
 *
 * <p>The message is written for the person using the screen, not for a developer: the controller
 * catches this and shows {@link #getMessage()} as it stands, the same way it shows the message of a
 * {@code DataAccessException}. That is why the sentences name the rule — "jpg, jpeg, png or webp",
 * "5 MB or smaller" — rather than the field or the method that failed.
 *
 * <p>The exception is unchecked so that a caller which cannot do anything about a missing file (the
 * permanent deletion of a listing, for instance) may ignore it without a {@code throws} clause on
 * every method in between.
 */
public class PhotoStoreException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception with a message fit for a screen.
     *
     * @param message the sentence the controller shows; must not be null
     */
    public PhotoStoreException(String message) {
        super(message);
    }

    /**
     * Creates the exception and keeps the cause for {@code printStackTrace} only.
     *
     * @param message the sentence the controller shows; must not be null
     * @param cause   the underlying {@code IOException}, kept for diagnosis
     */
    public PhotoStoreException(String message, Throwable cause) {
        super(message, cause);
    }
}
