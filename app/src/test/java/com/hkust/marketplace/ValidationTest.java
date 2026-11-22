package com.hkust.marketplace;

import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.validation.ListingValidator;
import com.hkust.marketplace.validation.PasswordPolicy;
import com.hkust.marketplace.validation.ReasonValidator;
import com.hkust.marketplace.validation.UserValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// What these tests pin down (9.9): the four validators, field by field.
//
// Every rule here is a sentence the user reads, so the case being checked is not only "accepted or
// refused" but which wording comes back:
//   - BR-1: the password rules run in one fixed order and the first failure is reported alone;
//   - BR-19: a written reason is required and bounded at 500 characters;
//   - BR-14 / BR-8: a sale carries a price of at most two decimals, a lend a whole number of days;
//   - BR-3: a full name is required and bounded at 80 characters.
//
// The validators are pure functions: no database, no JavaFX, no fixtures.
@DisplayName("Validators - the field rules of BR-1, BR-3, BR-8, BR-14 and BR-19")
class ValidationTest {

    // --- passwords (BR-1) ----------------------------------------------------------------------

    @Test
    @DisplayName("A password is judged empty, then short, then on its character classes")
    void password_reportsTheFirstFailedRuleInAFixedOrder() {
        // Expected: an absence of input is named as such, not as a length problem
        assertEquals(Optional.of("Password cannot be empty."), PasswordPolicy.validate(null));
        assertEquals(Optional.of("Password cannot be empty."), PasswordPolicy.validate(""));

        // Expected: length is decided before the character classes, so a short password is told to
        // be longer rather than told which class it lacks
        assertEquals(Optional.of("Password must be at least 8 characters."),
                PasswordPolicy.validate("Pass1"));
        assertEquals(Optional.of("Password must be at least 8 characters."),
                PasswordPolicy.validate("1234"));
    }

    @Test
    @DisplayName("An eight-character password still needs an upper case, a lower case and a digit")
    void password_needsAllThreeCharacterClasses() {
        // Input: eight characters, one class missing in each
        String noUpper = "password1";
        String noLower = "PASSWORD1";
        String noDigit = "Password";

        // Action + Expected
        assertEquals(Optional.of("Password should contain uppercase, lowercase and a digit."),
                PasswordPolicy.validate(noUpper));
        assertEquals(Optional.of("Password should contain uppercase, lowercase and a digit."),
                PasswordPolicy.validate(noLower));
        assertEquals(Optional.of("Password should contain uppercase, lowercase and a digit."),
                PasswordPolicy.validate(noDigit));

        // Expected: the three classes together pass, and the eight-character minimum is a boundary
        // that includes eight
        assertTrue(PasswordPolicy.validate("Password1").isEmpty());
        assertTrue(PasswordPolicy.validate("Passw0rd").isEmpty(), "exactly eight characters pass");
    }

    // --- written reasons (BR-19) ---------------------------------------------------------------

    @Test
    @DisplayName("A reason is required once trimmed, and is bounded at 500 characters")
    void reason_isRequiredAndBounded() {
        // Expected: null and blank are the same refusal
        assertEquals(Optional.of("A reason is required."), ReasonValidator.validate(null));
        assertEquals(Optional.of("A reason is required."), ReasonValidator.validate("   "));

        // Expected: the boundary belongs to the accepted side, one more character does not
        assertTrue(ReasonValidator.validate(repeat('a', ReasonValidator.MAX_LENGTH)).isEmpty());
        assertEquals(Optional.of("The reason must be at most 500 characters."),
                ReasonValidator.validate(repeat('a', ReasonValidator.MAX_LENGTH + 1)));

        // Expected: the limit is measured after trimming, because the trimmed text is what is stored
        assertTrue(ReasonValidator.validate("  " + repeat('a', ReasonValidator.MAX_LENGTH) + "  ").isEmpty());
    }

    // --- listings (BR-14, BR-8, BR-21) ---------------------------------------------------------

    @Test
    @DisplayName("A complete sale passes every field rule")
    void listing_acceptsACompleteSale() {
        // Input
        Listing listing = sale("Calculus Textbook", 180.0);

        // Action
        List<String> failures = ListingValidator.validate(listing);

        // Expected
        assertTrue(failures.isEmpty(), String.join(" / ", failures));
    }

    @Test
    @DisplayName("An empty form reports every failed field at once, so one attempt shows them all")
    void listing_reportsEveryFailedFieldTogether() {
        // Input: a listing nothing has been filled in for
        Listing empty = new Listing();

        // Action
        List<String> failures = ListingValidator.validate(empty);

        // Expected: title, category, description, meet-up, condition and type; the price and the
        // lending days are not judged while the type is unknown
        assertEquals(6, failures.size(), String.join(" / ", failures));
        assertTrue(failures.contains("An item name is required."), failures.toString());
        assertTrue(failures.contains("A description is required."), failures.toString());
        assertTrue(failures.contains("A category must be chosen from the list."), failures.toString());
        assertTrue(failures.contains("A condition must be chosen from the list."), failures.toString());
        assertTrue(failures.contains("A meet-up location must be chosen from the list."), failures.toString());
        assertTrue(failures.contains("A listing type must be chosen."), failures.toString());
    }

    @Test
    @DisplayName("A title is required and bounded at 120 characters")
    void title_isRequiredAndBounded() {
        // Expected
        assertEquals(Optional.of("An item name is required."), ListingValidator.validateTitle("  "));
        assertTrue(ListingValidator.validateTitle(repeat('a', ListingValidator.MAX_TITLE_LENGTH)).isEmpty());
        assertEquals(Optional.of("The item name must be at most 120 characters."),
                ListingValidator.validateTitle(repeat('a', ListingValidator.MAX_TITLE_LENGTH + 1)));
    }

    @Test
    @DisplayName("A sale needs a positive price with at most two decimals (BR-14)")
    void price_followsTheSaleRules() {
        // Expected: required, and not zero or negative
        assertEquals(Optional.of("A price is required for a sale."),
                ListingValidator.validatePrice(ListingType.SELL, null));
        assertEquals(Optional.of("The price must be greater than zero."),
                ListingValidator.validatePrice(ListingType.SELL, 0.0));
        assertEquals(Optional.of("The price must be greater than zero."),
                ListingValidator.validatePrice(ListingType.SELL, -5.0));

        // Expected: two decimals pass, three do not
        assertTrue(ListingValidator.validatePrice(ListingType.SELL, 99.99).isEmpty());
        assertTrue(ListingValidator.validatePrice(ListingType.SELL, 120.5).isEmpty());
        assertTrue(ListingValidator.validatePrice(ListingType.SELL, 180.0).isEmpty(),
                "a trailing zero is not a third decimal");
        assertEquals(Optional.of("The price must have at most two decimal places."),
                ListingValidator.validatePrice(ListingType.SELL, 99.999));

        // Expected: the field carries no meaning for a lend or a giveaway, and a number typed there
        // is refused rather than stored
        assertTrue(ListingValidator.validatePrice(ListingType.LEND, null).isEmpty());
        assertTrue(ListingValidator.validatePrice(ListingType.GIVEAWAY, null).isEmpty());
        assertEquals(Optional.of("Only a sale carries a price."),
                ListingValidator.validatePrice(ListingType.LEND, 50.0));
        assertEquals(Optional.of("Only a sale carries a price."),
                ListingValidator.validatePrice(ListingType.GIVEAWAY, 50.0));

        // Expected: without a type the price is left to the type check, which reports it separately
        assertTrue(ListingValidator.validatePrice(null, 50.0).isEmpty());
    }

    @Test
    @DisplayName("A price that parses as a double but is not an amount is refused, not thrown on")
    void price_refusesValuesThatParseButAreNotAmounts() {
        // Input: four strings a user can type into the price field that Double.parseDouble accepts
        double notANumber = Double.parseDouble("NaN");
        double infinity = Double.parseDouble("Infinity");
        double minusInfinity = Double.parseDouble("-Infinity");
        double overflowed = Double.parseDouble("1e999");

        // Expected: each is refused with one sentence rather than reaching BigDecimal.valueOf, which
        // throws on a value it has no decimal form for
        assertEquals(Optional.of("The price must be a number."),
                ListingValidator.validatePrice(ListingType.SELL, notANumber));
        assertEquals(Optional.of("The price must be a number."),
                ListingValidator.validatePrice(ListingType.SELL, infinity));
        assertEquals(Optional.of("The price must be a number."),
                ListingValidator.validatePrice(ListingType.SELL, minusInfinity));
        assertEquals(Optional.of("The price must be a number."),
                ListingValidator.validatePrice(ListingType.SELL, overflowed));

        // Expected: the whole-form check reports the same single failure and does not throw
        List<String> failures = ListingValidator.validate(sale("Calculus Textbook", notANumber));
        assertEquals(List.of("The price must be a number."), failures);
    }

    @Test
    @DisplayName("A lend needs a whole number of days, at least one (BR-8)")
    void lendingDays_followTheLendRules() {
        // Expected: required and at least one day
        assertEquals(Optional.of("A lending duration of at least one day is required for a lend."),
                ListingValidator.validateLendingDays(ListingType.LEND, null));
        assertEquals(Optional.of("A lending duration of at least one day is required for a lend."),
                ListingValidator.validateLendingDays(ListingType.LEND, 0));
        assertTrue(ListingValidator.validateLendingDays(ListingType.LEND, 1).isEmpty());
        assertTrue(ListingValidator.validateLendingDays(ListingType.LEND, 30).isEmpty());

        // Expected: the field carries no meaning for a sale or a giveaway, and a number typed there
        // is refused rather than stored
        assertTrue(ListingValidator.validateLendingDays(ListingType.SELL, null).isEmpty());
        assertTrue(ListingValidator.validateLendingDays(ListingType.GIVEAWAY, null).isEmpty());
        assertEquals(Optional.of("Only a lend carries a lending duration."),
                ListingValidator.validateLendingDays(ListingType.SELL, 30));
        assertEquals(Optional.of("Only a lend carries a lending duration."),
                ListingValidator.validateLendingDays(ListingType.GIVEAWAY, 30));
    }

    @Test
    @DisplayName("A listing carries at most six photos (BR-21)")
    void photos_areCappedAtSix() {
        // Input
        List<String> six = new ArrayList<>(Collections.nCopies(ListingValidator.MAX_PHOTOS, "photo.png"));
        List<String> seven = new ArrayList<>(Collections.nCopies(ListingValidator.MAX_PHOTOS + 1, "photo.png"));

        // Expected: no photos at all is allowed; a seventh is not
        assertTrue(ListingValidator.validatePhotos(null).isEmpty());
        assertTrue(ListingValidator.validatePhotos(six).isEmpty());
        assertEquals(Optional.of("At most 6 photos are allowed."),
                ListingValidator.validatePhotos(seven));
    }

    @Test
    @DisplayName("A category, a condition and a meet-up point come from the fixed lists")
    void closedVocabularies_rejectTypedValues() {
        // Expected: a value outside the list is refused, whether it is spelled differently or empty
        assertEquals(Optional.of("A category must be chosen from the list."),
                ListingValidator.validateCategory("Textbook"));
        assertTrue(ListingValidator.validateCategory("Textbooks").isEmpty());
        assertEquals(Optional.of("A condition must be chosen from the list."),
                ListingValidator.validateCondition("Good"));
        assertTrue(ListingValidator.validateCondition("Like New").isEmpty());
        assertEquals(Optional.of("A meet-up location must be chosen from the list."),
                ListingValidator.validateMeetupLocation(null));
        assertTrue(ListingValidator.validateMeetupLocation("Library").isEmpty());
    }

    // --- accounts (BR-3) -----------------------------------------------------------------------

    @Test
    @DisplayName("A full name is required once trimmed and bounded at 80 characters")
    void fullName_isRequiredAndBounded() {
        // Expected: a name of spaces fails the required check rather than passing as a short one
        assertEquals(Optional.of("Full name cannot be empty."), UserValidator.validateFullName(null));
        assertEquals(Optional.of("Full name cannot be empty."), UserValidator.validateFullName("   "));
        assertTrue(UserValidator.validateFullName(repeat('a', UserValidator.MAX_FULL_NAME_LENGTH)).isEmpty());
        assertEquals(Optional.of("Full name must be at most 80 characters."),
                UserValidator.validateFullName(repeat('a', UserValidator.MAX_FULL_NAME_LENGTH + 1)));
    }

    @Test
    @DisplayName("The password rule is not restated for accounts, it is the shared one")
    void newPassword_isTheSharedPolicy() {
        // Action + Expected: one definition, so a change of BR-1 reaches every form
        assertEquals(PasswordPolicy.validate("password1"), UserValidator.validateNewPassword("password1"));
        assertEquals(PasswordPolicy.validate(null), UserValidator.validateNewPassword(null));
        assertFalse(UserValidator.validateNewPassword("Password1").isPresent());
    }

    // --- fixtures ------------------------------------------------------------------------------

    private Listing sale(String title, double price) {
        Listing listing = new Listing();
        listing.setTitle(title);
        listing.setDescription("Used for one semester, no damage.");
        listing.setCategory("Textbooks");
        listing.setCondition("Used");
        listing.setMeetupLocation("Library");
        listing.setType(ListingType.SELL);
        listing.setPrice(price);
        return listing;
    }

    private static String repeat(char value, int times) {
        return String.valueOf(value).repeat(times);
    }
}
