package com.hkust.marketplace;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.db.SeedData;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.Notification;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.models.Review;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.jdbc.JdbcListingRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReviewRepository;
import com.hkust.marketplace.repository.jdbc.JdbcUserRepository;
import com.hkust.marketplace.services.ServiceResult;
import com.hkust.marketplace.utils.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Lab 7 - unit tests for the data paths used by the Admin portal.
//
// Why this class: the Admin controllers are private @FXML methods that build JavaFX nodes and show
// Alert dialogs, so they cannot be unit tested without a running JavaFX toolkit. What they depend on
// - the service calls and the model methods the Admin screens read - is plain Java and can be
// tested directly. Each test below is mapped to the Admin screen whose behaviour it pins down.
//
// How to write a unit test (the four steps from the lab):
//   1. Prepare the input for the method under test.
//   2. Write down the expected outcome.
//   3. Invoke the method with that input.
//   4. Compare the actual result with the expectation using Assertions.
//
// What changed with 9.6: the data no longer lives in a JVM-wide singleton. Each test gets a fresh
// in-memory database filled by SeedData, so tests cannot see each other's writes, no cleanup is
// needed, and an absolute size such as assertEquals(5, ...) is safe to assert on.
@DisplayName("Admin portal - data paths")
class AdminPortalDataTest {

    private static final String ADMIN = "admin";
    private static final String SELLER = "charlie";

    private Database database;
    private AppContext context;
    private JdbcListingRepository listings;
    private JdbcUserRepository users;
    private JdbcReviewRepository reviews;

    @BeforeEach
    void openSeededDatabase() {
        database = TestDatabase.open();
        SeedData.seedIfEmpty(database);
        context = AppContext.wire(database);
        listings = new JdbcListingRepository(database);
        users = new JdbcUserRepository(database);
        reviews = new JdbcReviewRepository(database);

        /* 2.2.1 The writes these screens reach are guarded, so the seeded administrator is the one
         * signed in. */
        SessionManager.login(users.findByUsername(ADMIN).orElseThrow());
    }

    @AfterEach
    void closeDatabase() {
        SessionManager.logout();
        context.stop();
    }

    // =============================================================================================
    // Listing review queue - "Listing Review & Approval" screen
    // =============================================================================================

    // Admin screen: "Listing Review & Approval" (AdminDashboardController#showReview).
    //
    // That screen lists PENDING_REVIEW listings only. The seed has one such listing (Mini Fridge,
    // by diana) and four live ones, so both directions can be checked without creating anything.
    @Test
    @DisplayName("Review queue returns pending listings only")
    void pendingListings_returnsOnlyListingsAwaitingReview() {
        // Action
        List<Listing> queue = context.listingService().pendingListings();

        // Expected
        assertEquals(1, queue.size(), "the seed leaves exactly one submission in the queue");
        assertEquals("Mini Fridge", queue.get(0).getTitle());
        assertTrue(queue.stream().allMatch(l -> l.getStatus() == ListingStatus.PENDING_REVIEW),
                "the review queue must not leak listings in other states");
    }

    // Admin "Approve" button (3.2.4): the listing goes live, leaves the queue and is stamped with
    // the deciding administrator.
    @Test
    @DisplayName("Approving sets a listing live and removes it from the review queue")
    void approve_setsTheListingLive() {
        // Input
        Listing pending = context.listingService().pendingListings().get(0);

        // Action
        ServiceResult result = context.listingService().approve(pending.getId(), ADMIN);

        // Expected
        assertTrue(result.isSuccess(), result.getMessage());
        Listing stored = listings.findById(pending.getId()).orElseThrow();
        assertEquals(ListingStatus.LIVE, stored.getStatus());
        assertEquals(ADMIN, stored.getReviewedBy());
        assertTrue(context.listingService().pendingListings().isEmpty());
        assertTrue(context.listingService().liveListings().stream()
                        .anyMatch(l -> l.getId().equals(pending.getId())),
                "an approved listing must appear among the live listings");
    }

    // Admin "Reject" button with a reason (3.2.5, BR-19): the reason is stored and the listing
    // leaves the queue.
    @Test
    @DisplayName("Rejecting stores the reason and removes the listing from the queue")
    void reject_storesTheReason() {
        // Input
        Listing pending = context.listingService().pendingListings().get(0);
        String reason = "Prohibited item";

        // Action
        ServiceResult result = context.listingService().reject(pending.getId(), ADMIN, reason);

        // Expected
        assertTrue(result.isSuccess(), result.getMessage());
        Listing stored = listings.findById(pending.getId()).orElseThrow();
        assertEquals(ListingStatus.REJECTED, stored.getStatus());
        assertEquals(reason, stored.getRejectionReason());
        assertTrue(context.listingService().pendingListings().isEmpty());
    }

    // Boundary of the reject flow: BR-19 lives in ReasonValidator now, so a blank reason is refused
    // by the service rather than stored verbatim as it was before the data layer was rebuilt.
    @Test
    @DisplayName("A blank rejection reason is refused and nothing is written")
    void reject_refusesABlankReason() {
        // Input
        Listing pending = context.listingService().pendingListings().get(0);

        // Action
        ServiceResult result = context.listingService().reject(pending.getId(), ADMIN, "   ");

        // Expected
        assertFalse(result.isSuccess());
        assertEquals("A reason is required.", result.getMessage());
        Listing stored = listings.findById(pending.getId()).orElseThrow();
        assertEquals(ListingStatus.PENDING_REVIEW, stored.getStatus(),
                "a refused rejection leaves the submission in the queue");
        assertNull(stored.getRejectionReason());
    }

    // =============================================================================================
    // Users - "Manage All Users" screen
    // =============================================================================================

    @Test
    @DisplayName("usersByRole(ADMIN) returns only admins and includes the seeded admin")
    void usersByRole_returnsOnlyAdmins() {
        // Action
        List<User> admins = context.userService().usersByRole(UserRole.ADMIN);

        // Expected
        assertEquals(1, admins.size(), "the seed creates exactly one administrator");
        assertEquals(ADMIN, admins.get(0).getUsername());
        assertEquals(UserRole.ADMIN, admins.get(0).getRole());
    }

    @Test
    @DisplayName("allUsers returns every seeded account")
    void allUsers_returnsSeededUsers() {
        // Action
        List<User> all = context.userService().allUsers();

        // Expected: admin, alice, bob, charlie, diana, eva
        assertEquals(6, all.size());
        assertNotNull(users.findByUsername(SELLER).orElse(null));
    }

    // =============================================================================================
    // Listings - "Manage All Listings" screen
    // =============================================================================================

    @Test
    @DisplayName("liveListings returns live listings only")
    void liveListings_returnsOnlyLiveListings() {
        // Action
        List<Listing> live = context.listingService().liveListings();

        // Expected: four of the five seeded listings are live
        assertEquals(4, live.size());
        for (Listing listing : live) {
            assertEquals(ListingStatus.LIVE, listing.getStatus(),
                    "liveListings must only contain LIVE listings");
        }
    }

    // The admin search box is case-insensitive, which now depends on the account lookup rather
    // than on the listing query: listings are read by identifier (9.3.12).
    @Test
    @DisplayName("The account lookup ignores the letter case of the username")
    void accountLookup_isCaseInsensitive() {
        // Action
        User lower = context.userService().find(SELLER).orElseThrow();
        User upper = context.userService().find("CHARLIE").orElseThrow();
        User mixed = context.userService().find("CHarLIe").orElseThrow();

        // Expected
        assertEquals(lower.getId(), upper.getId());
        assertEquals(lower.getId(), mixed.getId());
        assertFalse(context.listingService().listingsOf(lower.getId()).isEmpty(),
                "the seeded seller must own at least one listing");
    }

    // =============================================================================================
    // Price / type labels rendered on the Admin cards
    // =============================================================================================

    @Test
    @DisplayName("getPriceDisplay formats the price for each listing type")
    void getPriceDisplay_returnsFormattedPriceForEachType() {
        // Input
        Listing sellTen = listing(ListingType.SELL, 10.0);
        Listing sellNinePointFour = listing(ListingType.SELL, 9.4);
        Listing sellNinePointFive = listing(ListingType.SELL, 9.5);
        Listing sellNullPrice = listing(ListingType.SELL, null);
        Listing sellZero = listing(ListingType.SELL, 0.0);
        Listing lend = listing(ListingType.LEND, 50.0);
        Listing giveaway = listing(ListingType.GIVEAWAY, 0.0);

        // Expected
        assertEquals("HK$ 10", sellTen.getPriceDisplay());
        assertEquals("HK$ 9", sellNinePointFour.getPriceDisplay(), "9.4 must round to HK$ 9");
        assertEquals("HK$ 10", sellNinePointFive.getPriceDisplay(), "9.5 must round up to HK$ 10");
        assertEquals("Free", sellNullPrice.getPriceDisplay(),
                "a SELL listing without a price falls through to Free");
        assertEquals("HK$ 0", sellZero.getPriceDisplay(),
                "a zero price is a valid price, not a missing one");
        assertEquals("Borrow", lend.getPriceDisplay());
        assertEquals("Free", giveaway.getPriceDisplay());
    }

    @Test
    @DisplayName("getTypeDisplay returns the label for each listing type")
    void getTypeDisplay_returnsLabelForEachType() {
        // Expected
        assertEquals("For Sale", listing(ListingType.SELL, 10.0).getTypeDisplay());
        assertEquals("For Lending", listing(ListingType.LEND, null).getTypeDisplay());
        assertEquals("Giveaway", listing(ListingType.GIVEAWAY, null).getTypeDisplay());
    }

    // =============================================================================================
    // Reviews - "Seller Ratings Overview" screen
    // =============================================================================================

    // Hiding a review has two asymmetric consequences (BR-28): the seller no longer sees it, the
    // administrator still does, and the seller's average stops counting it.
    @Test
    @DisplayName("Hiding a review removes it from the seller list but keeps it for the admin")
    void hide_removesTheReviewFromTheSellerOnly() {
        // Input: the seeded review of charlie
        User seller = users.findByUsername(SELLER).orElseThrow();
        Review seeded = reviews.getReviewsReceivedBySellerId(seller.getId()).get(0);

        // Expected: visible to both views while it is not hidden
        assertEquals(1, context.reviewService().visibleForSeller(seller.getId()).size());
        assertEquals(3, context.reviewService().allReviews().size(),
                "the seed writes three reviews: one against a trade, one hidden");

        // Action
        ServiceResult result = context.reviewService().hide(seeded.getId(), "Abusive wording.", ADMIN);

        // Expected: gone from the seller view, still present for the administrator
        assertTrue(result.isSuccess(), result.getMessage());
        assertTrue(context.reviewService().visibleForSeller(seller.getId()).isEmpty());
        assertEquals(3, context.reviewService().allReviews().size(),
                "the admin overview must still show hidden reviews");
        assertEquals(0, users.findByUsername(SELLER).orElseThrow().getRatingCount(),
                "a hidden review no longer counts towards the average");
    }

    // =============================================================================================
    // Notification board - a seller's review flag (3.6.4)
    // =============================================================================================

    // 3.6.4 The board dispatches a "review" target to ReviewService.find, so the target the notice
    // stores has to be the review's own id; anything else would open nothing.
    @Test
    @DisplayName("A review flag gives the administrators a notification that reopens the review")
    void flagReview_notificationOpensTheReview() {
        // Input: charlie's visible review, and charlie signed in because flagging is guarded
        User seller = users.findByUsername(SELLER).orElseThrow();
        Review seeded = reviews.getReviewsReceivedBySellerId(seller.getId()).get(0);
        SessionManager.login(seller);

        // Action
        ServiceResult flagged = context.reviewService().flag(SELLER, seeded.getId(), "Unfair rating.");
        assertTrue(flagged.isSuccess(), flagged.getMessage());

        // Expected: one Moderation notice on the administrator's board, naming that review
        Notification notice = context.notificationService()
                .forUser(ADMIN, NotificationCategory.MODERATION).stream()
                .filter(candidate -> "Review flagged".equals(candidate.getTitle()))
                .findFirst().orElseThrow();
        assertEquals("review", notice.getTargetType());
        Review opened = context.reviewService().find(notice.getTargetId()).orElseThrow();
        assertEquals(seeded.getId(), opened.getId());
        assertTrue(opened.isFlagged());
        assertEquals("Unfair rating.", opened.getFlagReason());
    }

    // 3.6.4 / 3.8.6 Hiding is the decision taken on the flag, not a deletion: the notice keeps
    // opening, and the reason the seller gave is still there to read.
    @Test
    @DisplayName("A flagged review still opens after the administrator hides it")
    void flagReview_staysOpenableAfterHiding() {
        // Input: the same visible review, flagged first because a hidden one cannot be flagged
        User seller = users.findByUsername(SELLER).orElseThrow();
        Review seeded = reviews.getReviewsReceivedBySellerId(seller.getId()).get(0);
        SessionManager.login(seller);
        assertTrue(context.reviewService().flag(SELLER, seeded.getId(), "Unfair rating.").isSuccess());

        // Action
        SessionManager.login(users.findByUsername(ADMIN).orElseThrow());
        ServiceResult hidden = context.reviewService()
                .hide(seeded.getId(), "Checked with both parties.", ADMIN);

        // Expected: hidden, still flagged, and still reachable from the notification
        assertTrue(hidden.isSuccess(), hidden.getMessage());
        Review opened = context.reviewService().find(seeded.getId()).orElseThrow();
        assertTrue(opened.isHidden());
        assertTrue(opened.isFlagged(), "hiding must not erase the flag the notice points at");
        assertEquals("Unfair rating.", opened.getFlagReason());
    }

    // =============================================================================================
    // Users - deactivate / reactivate (3.3.6 / 3.3.7)
    // =============================================================================================

    @Test
    @DisplayName("deactivate and activate turn the account state, and a second call is refused")
    void stateChanges_toggleTheAccount() {
        // Input
        User seller = users.findByUsername(SELLER).orElseThrow();

        // Action
        ServiceResult deactivated = context.userService().deactivate(SELLER);

        // Expected
        assertTrue(deactivated.isSuccess(), deactivated.getMessage());
        assertFalse(users.findByUsername(SELLER).orElseThrow().isActive());

        // Action: the same call again (BR-20)
        ServiceResult again = context.userService().deactivate(SELLER);

        // Expected
        assertFalse(again.isSuccess());
        assertTrue(again.getMessage().contains("already deactivated"), again.getMessage());

        // Action
        ServiceResult activated = context.userService().activate(SELLER);

        // Expected
        assertTrue(activated.isSuccess(), activated.getMessage());
        assertTrue(users.findByUsername(SELLER).orElseThrow().isActive());
        assertNotNull(seller);
    }

    private static Listing listing(ListingType type, Double price) {
        Listing listing = new Listing();
        listing.setType(type);
        listing.setPrice(price);
        return listing;
    }
}
