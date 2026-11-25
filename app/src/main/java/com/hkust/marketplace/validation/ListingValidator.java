package com.hkust.marketplace.validation;

import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.ReferenceData;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Field-level checks for a listing, used by the seller's submission form and by both admin flows
 * that write a listing: the edit of BR-21 and the entry created on a seller's behalf (BR-22).
 *
 * <p>The same rules therefore apply whichever actor is typing, which is what BR-21 asks for: an
 * administrator editing a listing is held to the seller's form, not to a looser one.
 *
 * <p>Each method judges one field and returns the message to show, or {@link Optional#empty()} when
 * the value passes. {@link #validate(Listing)} runs all of them and returns every failure, so one
 * submission shows every field the administrator has to fix rather than one per attempt.
 *
 * <p>Nothing here writes, reads the database or touches JavaFX (9.5.10).
 *
 * <p>The class is stateless and cannot be instantiated.
 */
public final class ListingValidator {

    /** Longest accepted item name, in characters. */
    public static final int MAX_TITLE_LENGTH = 120;

    /** Most photos a listing may carry (BR-21). */
    public static final int MAX_PHOTOS = 6;

    private ListingValidator() {
        // Utility class: no instances.
    }

    /**
     * Checks an item name: present after trimming, at most {@value #MAX_TITLE_LENGTH} characters.
     *
     * @param title the value typed in the form, may be null
     * @return the message for the form, or empty when the name is acceptable
     */
    public static Optional<String> validateTitle(String title) {
        String trimmed = title == null ? "" : title.trim();
        if (trimmed.isEmpty()) {
            return Optional.of("An item name is required.");
        }
        if (trimmed.length() > MAX_TITLE_LENGTH) {
            return Optional.of("The item name must be at most " + MAX_TITLE_LENGTH + " characters.");
        }
        return Optional.empty();
    }

    /**
     * Checks a description: present after trimming.
     *
     * <p>A listing without a description leaves the buyer with nothing to decide on, so the field is
     * required rather than merely encouraged (BR-14 in the buyer part).
     *
     * @param description the value typed in the form, may be null
     * @return the message for the form, or empty when the description is acceptable
     */
    public static Optional<String> validateDescription(String description) {
        if (description == null || description.trim().isEmpty()) {
            return Optional.of("A description is required.");
        }
        return Optional.empty();
    }

    /**
     * Checks a category against the predefined list.
     *
     * @param category the value chosen in the form, may be null
     * @return the message for the form, or empty when the category is one of the list
     */
    public static Optional<String> validateCategory(String category) {
        return validateFromList(category, ReferenceData.CATEGORIES, "A category must be chosen from the list.");
    }

    /**
     * Checks a condition against the predefined list.
     *
     * @param condition the value chosen in the form, may be null
     * @return the message for the form, or empty when the condition is one of the list
     */
    public static Optional<String> validateCondition(String condition) {
        return validateFromList(condition, ReferenceData.CONDITIONS, "A condition must be chosen from the list.");
    }

    /**
     * Checks a meet-up location against the predefined list.
     *
     * @param meetupLocation the value chosen in the form, may be null
     * @return the message for the form, or empty when the location is one of the list
     */
    public static Optional<String> validateMeetupLocation(String meetupLocation) {
        return validateFromList(meetupLocation, ReferenceData.HKUST_LOCATIONS,
                "A meet-up location must be chosen from the list.");
    }

    /**
     * Checks the photo count, which is capped at {@value #MAX_PHOTOS} (BR-21).
     *
     * @param photoPaths the paths the form holds, may be null
     * @return the message for the form, or empty when the count is within the cap
     */
    public static Optional<String> validatePhotos(List<String> photoPaths) {
        if (photoPaths != null && photoPaths.size() > MAX_PHOTOS) {
            return Optional.of("At most " + MAX_PHOTOS + " photos are allowed.");
        }
        return Optional.empty();
    }

    /**
     * Checks the price of a sale (BR-14): greater than zero, at most two decimal places.
     *
     * <p>The value is read as a decimal rather than as a double so that "at most two decimal
     * places" is decided on what the user typed, not on what binary floating point made of it.
     * A lend or a giveaway carries no price at all, so a number typed there is refused rather than
     * stored: nothing on any screen would show it, and the buyer would never pay it.
     *
     * <p>A value that parsed as a double is not necessarily an amount. "NaN", "Infinity" and an
     * exponent large enough to overflow all parse, and all are refused here: they have no decimal
     * form, so {@link BigDecimal#valueOf(double)} would throw rather than let the check decide.
     *
     * @param type  the listing type, may be null
     * @param price the amount in HKD, may be null
     * @return the message for the form, or empty when the price is acceptable
     */
    public static Optional<String> validatePrice(ListingType type, Double price) {
        if (type != ListingType.SELL) {
            /* A missing type is reported by validate(...) itself; there is nothing to compare yet. */
            if (type == null || price == null) {
                return Optional.empty();
            }
            return Optional.of("Only a sale carries a price.");
        }
        if (price == null) {
            return Optional.of("A price is required for a sale.");
        }
        if (!Double.isFinite(price)) {
            /* 3.7.6 / 3.7.11 Typing "NaN" or "Infinity" into the price field parses, so the field
             * reaches this point; it is refused as a non-amount instead of being passed on. */
            return Optional.of("The price must be a number.");
        }
        BigDecimal amount = BigDecimal.valueOf(price).stripTrailingZeros();
        if (amount.signum() <= 0) {
            return Optional.of("The price must be greater than zero.");
        }
        if (amount.scale() > 2) {
            return Optional.of("The price must have at most two decimal places.");
        }
        return Optional.empty();
    }

    /**
     * Checks the lending duration of a lend: a whole number of days, at least one.
     *
     * <p>The duration is what a borrower's requested period is measured against (BR-8), so a lend
     * without one could never receive a valid request. A sale or a giveaway is not lent out, so a
     * duration typed there is refused rather than stored.
     *
     * @param type        the listing type, may be null
     * @param lendingDays the duration in days, may be null
     * @return the message for the form, or empty when the duration is acceptable
     */
    public static Optional<String> validateLendingDays(ListingType type, Integer lendingDays) {
        if (type != ListingType.LEND) {
            if (type == null || lendingDays == null) {
                return Optional.empty();
            }
            return Optional.of("Only a lend carries a lending duration.");
        }
        if (lendingDays == null || lendingDays < 1) {
            return Optional.of("A lending duration of at least one day is required for a lend.");
        }
        return Optional.empty();
    }

    /**
     * Checks every field of a listing and returns all the failures.
     *
     * @param listing the values the form holds; must not be null
     * @return one message per failing field, in form order; empty when the listing is acceptable
     */
    public static List<String> validate(Listing listing) {
        List<String> failures = new ArrayList<>();
        addFailure(failures, validateTitle(listing.getTitle()));
        addFailure(failures, validateCategory(listing.getCategory()));
        addFailure(failures, validateDescription(listing.getDescription()));
        addFailure(failures, validateMeetupLocation(listing.getMeetupLocation()));
        addFailure(failures, validateCondition(listing.getCondition()));
        if (listing.getType() == null) {
            failures.add("A listing type must be chosen.");
        }
        addFailure(failures, validatePrice(listing.getType(), listing.getPrice()));
        addFailure(failures, validateLendingDays(listing.getType(), listing.getLendingDays()));
        addFailure(failures, validatePhotos(listing.getPhotoPaths()));
        return failures;
    }

    private static Optional<String> validateFromList(String value, List<String> allowed, String message) {
        if (value == null || !allowed.contains(value)) {
            return Optional.of(message);
        }
        return Optional.empty();
    }

    private static void addFailure(List<String> failures, Optional<String> failure) {
        failure.ifPresent(failures::add);
    }
}
