package com.hkust.marketplace.validation;

import com.hkust.marketplace.utils.DummyDataService;

import java.util.Optional;

/**
 * Field-level checks for the two admin flows that write an account's fields: editing another
 * user (UC-A2 step 8.1.4) and editing the administrator's own profile (UC-C1).
 *
 * <p>Each method judges one field and returns the message to show, or {@link Optional#empty()}
 * when the value passes. Nothing here opens a dialog or touches the data store, so the rules can
 * be exercised by tests and reused by both flows without being written twice.
 *
 * <p>The password rule itself is not duplicated here: it stays in {@code
 * DummyDataService.checkPasswordStrength}, which the two registration screens already call. This
 * class only turns its string result into the same {@code Optional} shape as the full-name check.
 *
 * <p>The class is stateless and cannot be instantiated.
 */
public final class UserValidator {

    /** Longest accepted full name, in characters (BR-3). */
    public static final int MAX_FULL_NAME_LENGTH = 80;

    private UserValidator() {
        // Utility class: no instances.
    }

    /**
     * Checks a full name against BR-3: not empty once trimmed, at most 80 characters.
     *
     * <p>The length is measured after trimming, because the trimmed value is what the caller
     * stores. A name made only of spaces therefore fails the empty check rather than passing as a
     * short name.
     *
     * @param fullName the value typed in the form, may be null
     * @return the message for the form, or empty when the name is acceptable
     */
    public static Optional<String> validateFullName(String fullName) {
        String trimmed = fullName == null ? "" : fullName.trim();
        if (trimmed.isEmpty()) {
            return Optional.of("Full name cannot be empty.");
        }
        if (trimmed.length() > MAX_FULL_NAME_LENGTH) {
            return Optional.of("Full name must be at most " + MAX_FULL_NAME_LENGTH + " characters.");
        }
        return Optional.empty();
    }

    /**
     * Checks a new password against BR-1 by delegating to the shared password policy.
     *
     * <p>Called only when the administrator actually typed a new password; an empty field means
     * the existing password stays, which is the normal case when only the name is being corrected.
     *
     * @param rawPassword the password exactly as typed, may be null
     * @return the message naming the failed rule, or empty when the password is acceptable
     */
    public static Optional<String> validateNewPassword(String rawPassword) {
        String result = DummyDataService.checkPasswordStrength(rawPassword);
        return "OK".equals(result) ? Optional.empty() : Optional.of(result);
    }
}
