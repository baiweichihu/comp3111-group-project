package com.hkust.marketplace.validation;

import java.util.Optional;

/**
 * The single definition of what makes a password acceptable, used wherever a raw password is
 * about to be hashed: the two registration screens, the administrator creating an account, and the
 * administrator setting a password on another account or on their own (BR-1).
 *
 * <p>The rule is a pure function of the typed text. It does not hash, does not compare the two
 * password fields, and does not know which actor is acting, so the same judgement reaches every
 * entry point instead of drifting apart between them.
 *
 * <p>The messages returned here are shown to the user unchanged. They name the failed rule and
 * nothing else, so the caller can print the result as it is.
 *
 * <p>The class is stateless and cannot be instantiated.
 */
public final class PasswordPolicy {

    /** Shortest accepted password, in characters. */
    public static final int MIN_LENGTH = 8;

    private PasswordPolicy() {
        // Utility class: no instances.
    }

    /**
     * Checks a raw password against BR-1.
     *
     * <p>The three checks run in a fixed order and the first failure is reported alone: emptiness,
     * then length, then character classes. Reporting one rule at a time keeps the correction the
     * user has to make unambiguous; a list of every failing rule would be read as "start over".
     *
     * @param rawPassword the password exactly as typed, may be null
     * @return empty when the password is acceptable, otherwise the message naming the first failed
     *         rule
     */
    public static Optional<String> validate(String rawPassword) {
        if (rawPassword == null || rawPassword.isEmpty()) {
            return Optional.of("Password cannot be empty.");
        }
        if (rawPassword.length() < MIN_LENGTH) {
            return Optional.of("Password must be at least " + MIN_LENGTH + " characters.");
        }
        boolean hasUpper = rawPassword.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = rawPassword.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = rawPassword.chars().anyMatch(Character::isDigit);
        if (!hasUpper || !hasLower || !hasDigit) {
            return Optional.of("Password should contain uppercase, lowercase and a digit.");
        }
        return Optional.empty();
    }
}
