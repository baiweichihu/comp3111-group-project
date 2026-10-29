package com.hkust.marketplace;

import com.hkust.marketplace.models.*;
import com.hkust.marketplace.utils.DummyDataService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// Lab 7 - unit tests for the data paths used by the Admin portal.
//
// Why this class: the Admin controllers (AdminDashboardController, AdminLoginController) are
// private @FXML methods that build JavaFX nodes and show Alert dialogs, so they cannot be unit
// tested without a running JavaFX toolkit. The code they actually depend on - the DummyDataService
// queries and the model methods the Admin screens read and write - is plain Java and can be tested
// directly. Each test below is therefore mapped to the Admin screen whose behaviour it pins down.
//
// How to write a unit test (the four steps from the lab):
//   1. Prepare the input for the method under test.
//   2. Write down the expected outcome.
//   3. Invoke the method with that input.
//   4. Compare the actual result with the expectation using Assertions.
//
// Important: DummyDataService is a singleton with seeded demo data.
//   - Never assert an absolute size such as assertEquals(1, queue.size()): the seed data changes
//     over time and other tests mutate the same instance.
//   - Never assert exact timestamps: LocalDateTime.now() is called inside the constructors.
//   - Listings created by a test are removed again in cleanUpCreatedListings().
//   - Reviews cannot be removed: DummyDataService has no removeReview(). A review created here
//     therefore stays in the store, which is why it uses a unique seller name and the assertions
//     are contains-based instead of size-based.
//
// Running:
//   cd app
//   .\mvnw.cmd test        -> test report: target/surefire-reports/
//                          -> coverage:    target/site/jacoco/index.html
@DisplayName("Admin portal - data paths")
class AdminPortalDataTest {

    /** Every listing created by these tests is titled with this prefix, so it is never seed data. */
    private static final String TEST_TITLE_PREFIX = "LAB7-TEST-";

    private final DummyDataService data = DummyDataService.getInstance();

    /** Ids of the listings created by the current test; removed again afterwards. */
    private final List<String> createdListingIds = new ArrayList<>();

    // Test isolation. JUnit creates a fresh test class instance per test, but DummyDataService
    // lives for the whole JVM, so every object stored in it must be undone here.
    @AfterEach
    void cleanUpCreatedListings() {
        createdListingIds.forEach(data::removeListing);
        createdListingIds.clear();
    }

    // ---------------------------------------------------------------------------------------------
    // Helpers - keep inputs short and readable inside the tests
    // ---------------------------------------------------------------------------------------------

    // Builds a listing with a unique title, registers it in the data store and remembers its id
    // so the cleanup above can remove it.
    private Listing addTestListing(String suffix, ListingType type, ListingStatus status, Double price) {
        Listing listing = new Listing();
        listing.setTitle(TEST_TITLE_PREFIX + suffix);
        listing.setDescription("Created by AdminPortalDataTest, not real demo data.");
        listing.setCategory("Electronics");
        listing.setCondition("Like New");
        listing.setType(type);
        listing.setPrice(price);
        listing.setMeetupLocation("Library");
        listing.setSellerUsername("charlie");
        listing.setSellerFullName("Charlie Lee");
        listing.setStatus(status);
        data.addListing(listing);           // assigns "L<counter>" because the id is still null
        createdListingIds.add(listing.getId());
        return listing;
    }

    // =============================================================================================
    // Listing review queue - "Listing Review & Approval" screen
    // =============================================================================================

    // Admin screen: "Listing Review & Approval" (AdminDashboardController#showReview).
    //
    // That screen only lists PENDING_REVIEW listings and reads
    // DummyDataService#getPendingListings(). Two things can go wrong and both are covered here:
    // a listing that still waits for review is missing from the queue (false negative), or a
    // listing that is already live shows up again (false positive - the admin would approve twice).
    @Test
    @DisplayName("Review queue returns pending listings only")
    void getPendingListings_returnsOnlyListingsAwaitingReview() {
        // Input
        Listing pending = addTestListing("pending-mouse", ListingType.SELL, ListingStatus.PENDING_REVIEW, 80.0);
        Listing live = addTestListing("live-keyboard", ListingType.SELL, ListingStatus.LIVE, 120.0);

        // Action
        List<Listing> queue = data.getPendingListings();

        // Expected
        assertTrue(queue.contains(pending),
                "a PENDING_REVIEW listing must appear in the admin review queue");
        assertFalse(queue.contains(live),
                "a LIVE listing must not appear in the admin review queue");
        assertTrue(queue.stream().allMatch(l -> l.getStatus() == ListingStatus.PENDING_REVIEW),
                "the review queue must not leak listings in other states");
    }

    // Admin "Approve" button (AdminDashboardController lines 89-95).
    @Test
    @DisplayName("Approving sets a listing live and removes it from the review queue")
    void updateListing_approvedListingLeavesReviewQueue() {
        // Input
        Listing listing = addTestListing("approve-me", ListingType.SELL, ListingStatus.PENDING_REVIEW, 120.0);

        // Action
        listing.setStatus(ListingStatus.LIVE);
        data.updateListing(listing);

        // Expected
        assertFalse(data.getPendingListings().contains(listing),
                "the approved listing must no longer be in the review queue");
        assertEquals(ListingStatus.LIVE, data.findListing(listing.getId()).getStatus(),
                "the listing must become LIVE after approval");
        assertTrue(data.getLiveListings().contains(listing),
                "an approved listing must become visible in the live listings");
    }

    // Admin "Reject" button with a reason (AdminDashboardController lines 112-118).
    @Test
    @DisplayName("Rejecting sets a listing rejected and removes it from the review queue")
    void updateListing_rejectedListingLeavesReviewQueue() {
        // Input
        Listing listing = addTestListing("reject-me", ListingType.SELL, ListingStatus.PENDING_REVIEW, 120.0);
        String reason = "Prohibited item";

        // Action
        listing.setStatus(ListingStatus.REJECTED);
        listing.setRejectionReason(reason);
        data.updateListing(listing);

        // Expected
        assertFalse(data.getPendingListings().contains(listing),
                "the rejected listing must no longer be in the review queue");
        assertEquals(ListingStatus.REJECTED, data.findListing(listing.getId()).getStatus(),
                "the listing must become REJECTED after rejection");
        assertEquals(reason, data.findListing(listing.getId()).getRejectionReason(),
                "the stored rejection reason must not be changed");
    }

    // Boundary of the reject flow: the dialog blocks a blank reason, the model does not.
    // This test documents that asymmetry instead of assuming the model validates anything.
    @Test
    @DisplayName("A blank rejection reason is stored verbatim (the model does not validate it)")
    void updateListing_blankRejectionReasonIsStoredWithoutValidation() {
        // Input
        Listing listing = addTestListing("reject-me-with-blank-reason", ListingType.SELL,
                ListingStatus.PENDING_REVIEW, 120.0);
        String reason = "  ";

        // Action
        listing.setStatus(ListingStatus.REJECTED);
        listing.setRejectionReason(reason);
        data.updateListing(listing);

        // Expected
        Listing stored = data.findListing(listing.getId());
        assertEquals(ListingStatus.REJECTED, stored.getStatus(),
                "the listing must be rejected even though the reason is blank");
        assertEquals(reason, stored.getRejectionReason(),
                "the model must store the reason verbatim - it does not trim and does not reject blanks");
        assertTrue(stored.getRejectionReason().isBlank(),
                "documenting the current behaviour: a whitespace-only reason survives the model layer");
    }

    // =============================================================================================
    // Users - "Manage All Users" screen
    // =============================================================================================

    // AdminDashboardController line 188 iterates getAllUsers(); the role filter is what the
    // "Admins only" view relies on.
    @Test
    @DisplayName("getUsersByRole(ADMIN) returns only admins and includes the seeded admin")
    void getUsersByRole_returnsOnlyAdminUsersIncludingSeededAdmin() {
        // Input
        List<User> admins = data.getUsersByRole(UserRole.ADMIN);

        // Expected
        assertFalse(admins.isEmpty(), "there must be at least the seeded admin account");
        for (User user : admins) {
            assertEquals(UserRole.ADMIN, user.getRole(),
                    "unexpected role " + user.getRole() + " for user @" + user.getUsername());
        }

        User seededAdmin = data.findUser("admin");
        assertNotNull(seededAdmin, "the seeded admin account must exist");
        assertTrue(admins.contains(seededAdmin),
                "the seeded admin account must appear in the admin list");
    }

    @Test
    @DisplayName("getAllUsers returns every seeded user")
    void getAllUsers_returnsSeededUsers() {
        // Input
        Collection<User> allUsers = data.getAllUsers();

        // Expected
        assertFalse(allUsers.isEmpty(), "the returned users must not be empty");
        User seededSeller = data.findUser("charlie");
        assertNotNull(seededSeller, "the seeded seller account must exist");
        assertTrue(allUsers.contains(seededSeller),
                "the returned users must contain the seeded seller");
    }

    // =============================================================================================
    // Listings - "Manage All Listings" screen
    // =============================================================================================

    // Both directions matter: a LIVE listing must be included (false negative) and a listing in
    // any other state must not be (false positive). Asserting only "every element is LIVE" would
    // still pass if the method returned an empty list.
    @Test
    @DisplayName("getLiveListings returns live listings only")
    void getLiveListings_returnsOnlyLiveListings() {
        // Input
        Listing live = addTestListing("live-desk", ListingType.SELL, ListingStatus.LIVE, 300.0);
        Listing pending = addTestListing("pending-desk", ListingType.SELL, ListingStatus.PENDING_REVIEW, 300.0);

        // Expected
        List<Listing> listings = data.getLiveListings();
        assertTrue(listings.contains(live), "a LIVE listing must appear in the live listings");
        assertFalse(listings.contains(pending), "a PENDING_REVIEW listing must not appear there");
        for (Listing listing : listings) {
            assertEquals(ListingStatus.LIVE, listing.getStatus(),
                    "getLiveListings must only contain LIVE listings");
        }
    }

    // The Admin search box is case-insensitive, which depends entirely on this query.
    // Titles are compared instead of Listing objects because Listing does not override equals().
    @Test
    @DisplayName("getListingsBySeller ignores the letter case of the username")
    void getListingsBySeller_isCaseInsensitive() {
        // Input
        List<Listing> lowerCase = data.getListingsBySeller("charlie");
        List<Listing> upperCase = data.getListingsBySeller("CHARLIE");
        List<Listing> mixedCase = data.getListingsBySeller("CHarLIe");

        // Expected
        List<String> expectedTitles = lowerCase.stream().map(Listing::getTitle).toList();
        assertFalse(expectedTitles.isEmpty(), "the seeded seller charlie must own at least one listing");
        assertEquals(expectedTitles, upperCase.stream().map(Listing::getTitle).toList(),
                "getListingsBySeller() must be case insensitive");
        assertEquals(expectedTitles, mixedCase.stream().map(Listing::getTitle).toList(),
                "getListingsBySeller() must be case insensitive");
    }

    // =============================================================================================
    // Price / type labels rendered on the Admin cards
    // =============================================================================================

    // Listing#getPriceDisplay: SELL + price -> "HK$ n", LEND -> "Borrow", otherwise "Free".
    // %.0f rounds half up, which is why 9.4 becomes "HK$ 9" and 9.5 becomes "HK$ 10".
    @Test
    @DisplayName("getPriceDisplay formats the price for each listing type")
    void getPriceDisplay_returnsFormattedPriceForEachType() {
        // Input
        Listing sellTen = addTestListing("coffee-10.0", ListingType.SELL, ListingStatus.PENDING_REVIEW, 10.0);
        Listing sellNinePointFour = addTestListing("coffee-9.4", ListingType.SELL, ListingStatus.PENDING_REVIEW, 9.4);
        Listing sellNinePointFive = addTestListing("coffee-9.5", ListingType.SELL, ListingStatus.PENDING_REVIEW, 9.5);
        Listing sellNullPrice = addTestListing("coffee-null", ListingType.SELL, ListingStatus.LIVE, null);
        Listing sellZero = addTestListing("coffee-0.0", ListingType.SELL, ListingStatus.REJECTED, 0.0);
        Listing lend = addTestListing("football", ListingType.LEND, ListingStatus.LIVE, 50.0);
        Listing giveaway = addTestListing("stickers", ListingType.GIVEAWAY, ListingStatus.REJECTED, 0.0);

        // Expected
        assertEquals("HK$ 10", sellTen.getPriceDisplay(),
                "a SELL listing must show its price");
        assertEquals("HK$ 9", sellNinePointFour.getPriceDisplay(),
                "9.4 must round to HK$ 9");
        assertEquals("HK$ 10", sellNinePointFive.getPriceDisplay(),
                "9.5 must round up to HK$ 10");
        assertEquals("Free", sellNullPrice.getPriceDisplay(),
                "a SELL listing without a price falls through to Free");
        assertEquals("HK$ 0", sellZero.getPriceDisplay(),
                "a zero price is a valid price, not a missing one");
        assertEquals("Borrow", lend.getPriceDisplay(),
                "a LEND listing must show Borrow");
        assertEquals("Free", giveaway.getPriceDisplay(),
                "a GIVEAWAY listing must show Free");
    }

    @Test
    @DisplayName("getTypeDisplay returns the label for each listing type")
    void getTypeDisplay_returnsLabelForEachType() {
        // Input
        Listing sell = addTestListing("coffee", ListingType.SELL, ListingStatus.PENDING_REVIEW, 10.0);
        Listing lend = addTestListing("football", ListingType.LEND, ListingStatus.LIVE, 50.0);
        Listing giveaway = addTestListing("stickers", ListingType.GIVEAWAY, ListingStatus.REJECTED, 0.0);

        // Expected
        assertEquals("For Sale", sell.getTypeDisplay(),
                "a SELL listing must be labelled For Sale");
        assertEquals("For Lending", lend.getTypeDisplay(),
                "a LEND listing must be labelled For Lending");
        assertEquals("Giveaway", giveaway.getTypeDisplay(),
                "a GIVEAWAY listing must be labelled Giveaway");
    }

    // =============================================================================================
    // Reviews - "Seller Ratings Overview" screen
    // =============================================================================================

    // AdminDashboardController lines 304-309 flip Review#hidden. The consequence is asymmetric:
    // getReviewsForSeller() filters hidden reviews out (the seller loses them), while
    // getAllReviews() keeps them (the admin still sees what was hidden).
    @Test
    @DisplayName("Hiding a review removes it from the seller list but keeps it for the admin")
    void getReviewsForSeller_hiddenReviewIsExcludedButKeptForAdmin() {
        // Input - Review has no all-args constructor, so seed it through setters
        Review review = new Review();
        review.setBuyerUsername("lab7-review-buyer");
        review.setSellerUsername("lab7-review-seller");
        review.setListingTitle("Lab7 test listing");
        review.setRating(2);
        review.setComment("Created by AdminPortalDataTest.");
        data.addReview(review);

        // Expected - visible to both views while it is not hidden
        assertTrue(data.getAllReviews().contains(review),
                "the new review must be stored");
        assertTrue(data.getReviewsForSeller("lab7-review-seller").contains(review),
                "a visible review must appear in the seller's list");

        // Action - the admin clicks "Hide"
        review.setHidden(true);

        // Expected - gone from the seller view, still present for the admin
        assertFalse(data.getReviewsForSeller("lab7-review-seller").contains(review),
                "a hidden review must not appear in the seller's list");
        assertTrue(data.getAllReviews().contains(review),
                "the admin overview must still show hidden reviews");
    }

    // =============================================================================================
    // Users - deactivate / reactivate (AdminDashboardController lines 210-213)
    // =============================================================================================

    // A freshly created user, never the seeded "admin" object: mutating seed data would leak into
    // the other tests through the shared singleton.
    @Test
    @DisplayName("setActive deactivates and reactivates a user")
    void setActive_togglesUserActiveFlag() {
        // Input
        User user = new User("lab7-deactivate-me", "Lab7 Test User", "password1", UserRole.BUYER);

        // Action
        user.setActive(false);

        // Expected
        assertFalse(user.isActive(), "the admin must be able to deactivate a user");

        // Action
        user.setActive(true);

        // Expected
        assertTrue(user.isActive(), "the admin must be able to reactivate a user");
    }
}
