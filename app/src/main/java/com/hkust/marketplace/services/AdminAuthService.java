package com.hkust.marketplace.services;

import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.utils.DummyDataService;
import com.hkust.marketplace.utils.PasswordHasher;

/**
 * Sign-in rules for the admin portal (Task 3.1, UC-C1).
 *
 * <p>Keeping the rules here rather than inside {@code AdminLoginController} means they can be
 * exercised without starting JavaFX: the controller only maps a {@link Status} to a message.
 *
 * <p>The checks run in a fixed order and the first failure wins, which is what makes the messages
 * consistent with the use case:
 * <ol>
 *   <li>an empty field is rejected first, before any lookup;</li>
 *   <li>an unknown username and a wrong password produce the same status, so the screen cannot
 *       be used to find out which usernames exist (A4);</li>
 *   <li>a correct password belonging to a buyer or a seller is reported separately (A5, BR-5);</li>
 *   <li>a deactivated account is reported separately, and only after the password matched, so the
 *       account state is not leaked to someone who does not know the password (A6, BR-15).</li>
 * </ol>
 *
 * <p>Passwords are compared against the stored PBKDF2 hash and never against a plaintext value
 * (BR-4); see {@link PasswordHasher}.
 */
public final class AdminAuthService {

    /** Outcome of one sign-in attempt. */
    public enum Status {

        /** Every check passed; {@link Result#getUser()} holds the account. */
        SUCCESS,

        /** The username or the password was missing. */
        EMPTY_INPUT,

        /** No such account, or the password does not match. */
        INVALID_CREDENTIALS,

        /** The account exists and the password matched, but it is not an admin account. */
        WRONG_ROLE,

        /** The account exists, is an admin, and the password matched, but it is deactivated. */
        INACTIVE_ACCOUNT
    }

    /** A status paired with the account that signed in, if any. */
    public static final class Result {

        private final Status status;
        private final User user;

        private Result(Status status, User user) {
            this.status = status;
            this.user = user;
        }

        /** Returns the outcome of the attempt. */
        public Status getStatus() {
            return status;
        }

        /**
         * Returns the authenticated account.
         *
         * @return the account when the status is {@link Status#SUCCESS}, otherwise {@code null}
         */
        public User getUser() {
            return user;
        }

        /** Tells whether the attempt passed every check. */
        public boolean isSuccess() {
            return status == Status.SUCCESS;
        }
    }

    private AdminAuthService() {
        // Utility class: no instances.
    }

    /**
     * Checks one pair of credentials against the stored accounts.
     *
     * <p>The username is trimmed and matched case-insensitively, matching the way
     * {@link DummyDataService} stores accounts. A null username or password is treated as empty
     * rather than rejected with an exception, because both values come straight from text fields.
     *
     * @param username the username as typed, may be null
     * @param password the raw password as typed, may be null
     * @return the outcome; never null
     */
    public static Result authenticate(String username, String password) {
        String name = username == null ? "" : username.trim();
        if (name.isEmpty() || password == null || password.isEmpty()) {
            return new Result(Status.EMPTY_INPUT, null);
        }
        User user = DummyDataService.getInstance().findUser(name);
        if (user == null || !PasswordHasher.verify(password, user.getPasswordHash())) {
            return new Result(Status.INVALID_CREDENTIALS, null);
        }
        if (user.getRole() != UserRole.ADMIN) {
            return new Result(Status.WRONG_ROLE, null);
        }
        if (!user.isActive()) {
            return new Result(Status.INACTIVE_ACCOUNT, null);
        }
        return new Result(Status.SUCCESS, user);
    }
}
