package com.hkust.marketplace.services;

import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.AccountLookup;
import com.hkust.marketplace.utils.PasswordHasher;

import java.util.Optional;

/**
 * Sign-in rules shared by the three portals (9.5.2).
 *
 * <p>The three screens ask the same question with a different expected role: buy, sell or
 * administer. Keeping one implementation here rather than one per portal means the order of the
 * checks and the wording of each outcome cannot drift apart between them.
 *
 * <p>The checks run in a fixed order and the first failure wins:
 * <ol>
 *   <li>an empty field is rejected first, before any lookup;</li>
 *   <li>an unknown username and a wrong password produce the same status, so a screen cannot be
 *       used to find out which usernames exist (A4);</li>
 *   <li>a correct password belonging to the wrong role is reported separately, which is why the
 *       password is checked before the role: only someone who knows the password learns the role
 *       (A5, BR-5);</li>
 *   <li>a deactivated account is reported separately, and only after the password matched, so the
 *       account state is not leaked either (A6, BR-15).</li>
 * </ol>
 *
 * <p>Passwords are compared against the stored hash and never against a plaintext value (BR-4);
 * see {@link PasswordHasher}. The account returned by the lookup already carries the stored hash,
 * so it is passed on as it is — hashing it again would break every later comparison.
 */
public final class AuthService {

    /** Outcome of one sign-in attempt. */
    public enum Status {

        /** Every check passed; {@link Result#getUser()} holds the account. */
        SUCCESS,

        /** The username or the password was missing. */
        EMPTY_INPUT,

        /** No such account, or the password does not match. */
        INVALID_CREDENTIALS,

        /** The password matched, but the account has another role than the one expected. */
        WRONG_ROLE,

        /** The password matched and the role is right, but the account is deactivated. */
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

    private final AccountLookup accounts;

    /**
     * @param accounts the lookup the rules read accounts through; never null
     */
    public AuthService(AccountLookup accounts) {
        this.accounts = accounts;
    }

    /**
     * Checks one pair of credentials against the stored accounts.
     *
     * <p>The username is trimmed and matched case-insensitively, which is how the account table
     * stores it (1.2.3). A null username or password counts as empty rather than being rejected
     * with an exception, because both values come straight from text fields.
     *
     * @param username        the username as typed, may be null
     * @param rawPassword     the password as typed, may be null
     * @param expectedRole    the role this portal signs in; the account must have exactly this role
     * @return the outcome; never null
     */
    public Result authenticate(String username, String rawPassword, UserRole expectedRole) {
        String name = username == null ? "" : username.trim();
        if (name.isEmpty() || rawPassword == null || rawPassword.isEmpty()) {
            return new Result(Status.EMPTY_INPUT, null);
        }
        Optional<User> found = accounts.findByUsername(name);
        if (found.isEmpty() || !PasswordHasher.verify(rawPassword, found.get().getPasswordHash())) {
            return new Result(Status.INVALID_CREDENTIALS, null);
        }
        User user = found.get();
        if (user.getRole() != expectedRole) {
            return new Result(Status.WRONG_ROLE, null);
        }
        if (!user.isActive()) {
            return new Result(Status.INACTIVE_ACCOUNT, null);
        }
        return new Result(Status.SUCCESS, user);
    }
}
