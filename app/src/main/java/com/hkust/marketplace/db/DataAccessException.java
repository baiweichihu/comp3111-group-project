package com.hkust.marketplace.db;

import java.sql.SQLException;

/**
 * A failure in the data layer, reported as an unchecked exception.
 *
 * <p>Drivers throw {@link SQLException}, which is checked and carries a message written for a
 * developer ("[SQLITE_CONSTRAINT_UNIQUE] A UNIQUE constraint failed (UNIQUE constraint failed:
 * users.username)"). Every layer between the repository and the screen would otherwise have to
 * declare it. It is wrapped here instead, once, so that:
 *
 * <ul>
 *   <li>repository and service signatures stay free of {@code throws SQLException};</li>
 *   <li>a caller that has something better to do with a failure can catch this type;</li>
 *   <li>the controller can print {@link #getMessage()}, which already reads as a sentence, and
 *       nothing else has to be shown to the user (9.2.4).</li>
 * </ul>
 *
 * <p>Unchecked on purpose: a failed write is not something a screen can recover from by retrying
 * the same call, so there is no call site that benefits from being forced to handle it.
 */
public class DataAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception with a message that is already fit to be shown.
     *
     * @param message what failed, in one sentence
     */
    public DataAccessException(String message) {
        super(message);
    }

    /**
     * Creates the exception with a message and the cause it was translated from.
     *
     * @param message what failed, in one sentence
     * @param cause   the original failure, kept for stack traces
     */
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Translates a driver failure into one of these, keeping the driver's own wording.
     *
     * <p>The result reads as {@code context: driver message}. The context names what the programme
     * was trying to do, which the driver does not know; the driver message names the constraint or
     * the file that was at fault, which the context cannot. If the driver supplied no message the
     * context stands alone.
     *
     * @param context what the programme was trying to do, such as {@code "Could not save the listing"}
     * @param cause   the driver failure
     * @return a new exception carrying both, with {@code cause} attached
     */
    public static DataAccessException wrap(String context, SQLException cause) {
        String detail = cause == null ? null : cause.getMessage();
        String message = (detail == null || detail.isBlank()) ? context : context + ": " + detail;
        return new DataAccessException(message, cause);
    }
}
