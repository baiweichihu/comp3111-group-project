package com.hkust.marketplace;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.DealStatusChange;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingReport;
import com.hkust.marketplace.models.ListingReportStatus;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.Notification;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.models.Offer;
import com.hkust.marketplace.models.OfferStatus;
import com.hkust.marketplace.models.Review;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.AuditRepository;
import com.hkust.marketplace.repository.jdbc.JdbcAuditRepository;
import com.hkust.marketplace.repository.jdbc.JdbcDealRepository;
import com.hkust.marketplace.repository.jdbc.JdbcListingRepository;
import com.hkust.marketplace.repository.jdbc.JdbcOfferRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReportRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReviewRepository;
import com.hkust.marketplace.repository.jdbc.JdbcUserRepository;
import com.hkust.marketplace.services.AuthService;
import com.hkust.marketplace.services.DealService;
import com.hkust.marketplace.services.ListingService;
import com.hkust.marketplace.services.ReportService;
import com.hkust.marketplace.services.ReviewService;
import com.hkust.marketplace.services.ServiceResult;
import com.hkust.marketplace.services.UserService;
import com.hkust.marketplace.utils.AdminGuard;
import com.hkust.marketplace.utils.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// What these tests pin down (9.5): the rules that reach more than one table.
//
// The service layer is where the cross-table behaviour lives, and each of these cases exists
// because a single call has to leave several rows in a consistent state or leave none changed:
//   - a takedown, which also declines offers, cancels deals, actions reports and notifies;
//   - an account deletion, which is refused while a record blocks it and otherwise removes the
//     account, its notifications and its offers and writes an audit entry;
//   - a hiding, which also recalculates the seller's average;
//   - a status change of a deal, which also appends the transition the record of 3.5 prints (9.12);
//   - the refusals that BR-19, BR-20, BR-13 and BR-24 require.
//
// Every test runs against an in-memory database of its own (TestDatabase), so nothing is shared
// between classes and no cleanup is needed beyond closing it.
@DisplayName("Service layer - cross-table rules of 9.5")
class ServiceLayerTest {

    private static final String ADMIN = "admin";
    private static final String SELLER = "charlie";
    private static final String BUYER = "alice";

    private Database database;
    private AppContext context;

    private JdbcUserRepository users;
    private JdbcListingRepository listings;
    private JdbcOfferRepository offers;
    private JdbcDealRepository deals;
    private JdbcReviewRepository reviews;
    private JdbcReportRepository reports;
    private AuditRepository audits;

    private User seller;
    private User buyer;

    @BeforeEach
    void openDatabase() {
        database = TestDatabase.open();
        context = AppContext.wire(database);

        users = new JdbcUserRepository(database);
        listings = new JdbcListingRepository(database);
        offers = new JdbcOfferRepository(database);
        deals = new JdbcDealRepository(database);
        reviews = new JdbcReviewRepository(database);
        reports = new JdbcReportRepository(database);
        audits = new JdbcAuditRepository(database);

        users.insert(new User(ADMIN, "Administrator", "Admin123", UserRole.ADMIN));
        seller = new User(SELLER, "Charlie Lee", "password1", UserRole.SELLER);
        users.insert(seller);
        buyer = new User(BUYER, "Alice Chan", "password1", UserRole.BUYER);
        users.insert(buyer);

        /* 2.2.1 The administrator-only writes below are reached through the guard, so the fixture
         * signs an administrator in; the two guard cases sign out again themselves. */
        SessionManager.login(users.findByUsername(ADMIN).orElseThrow());
    }

    @AfterEach
    void closeDatabase() {
        SessionManager.logout();
        context.stop();
    }

    // --- who may write (2.2.1) ------------------------------------------------------------------

    @Test
    @DisplayName("A write without an administrator session is refused and changes nothing")
    void adminWrite_withoutASession_isRefused() {
        // Input: a pending submission, and nobody signed in
        Listing listing = pendingListing("Statistics Textbook");
        SessionManager.logout();

        // Action
        ServiceResult result = context.listingService().approve(listing.getId(), ADMIN);

        // Expected: the session decides, not the username the call carries
        assertFalse(result.isSuccess());
        assertEquals(AdminGuard.NOT_ADMIN, result.getMessage());
        assertEquals(ListingStatus.PENDING_REVIEW,
                listings.findById(listing.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("An administrator deactivated after signing in is refused on the next write (BR-25)")
    void adminWrite_afterTheAccountWasDeactivated_isRefused() {
        // Input: the signed-in administrator is deactivated in the stored row
        User admin = users.findByUsername(ADMIN).orElseThrow();
        admin.setActive(false);
        users.update(admin);

        // Action
        ServiceResult result = context.userService().deactivate(SELLER);

        // Expected: the session ended, and the target kept its state
        assertEquals(AdminGuard.SESSION_ENDED, result.getMessage());
        assertNull(SessionManager.getCurrentUser());
        assertTrue(users.findByUsername(SELLER).orElseThrow().isActive());
    }

    // --- review of submissions (3.2) ------------------------------------------------------------

    @Test
    @DisplayName("Approving a pending submission makes it live and tells the seller")
    void approve_makesTheListingLive() {
        // Input
        Listing listing = pendingListing("Calculus Textbook");
        ListingService service = context.listingService();

        // Action
        ServiceResult result = service.approve(listing.getId(), ADMIN);

        // Expected
        assertTrue(result.isSuccess(), result.getMessage());
        Listing stored = listings.findById(listing.getId()).orElseThrow();
        assertEquals(ListingStatus.LIVE, stored.getStatus());
        assertEquals(ADMIN, stored.getReviewedBy());
        assertNotNull(stored.getReviewedAt());
        assertTrue(hasNotification(SELLER, "Listing approved"));
    }

    @Test
    @DisplayName("Approving a listing that is not pending is refused, naming its state")
    void approve_refusesAListingNotUnderReview() {
        // Input: a live listing
        Listing listing = liveListing("MacBook Charger");

        // Action
        ServiceResult result = context.listingService().approve(listing.getId(), ADMIN);

        // Expected
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("Live"), result.getMessage());
        assertEquals(ListingStatus.LIVE, listings.findById(listing.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("A deactivated seller's submission cannot be approved, but it can still be rejected")
    void approve_refusesTheSubmissionOfADeactivatedSeller() {
        // Input: a submission whose seller loses the right to sign in
        Listing listing = pendingListing("Statistics Textbook");
        User retired = users.findByUsername(SELLER).orElseThrow();
        retired.setActive(false);
        users.update(retired);

        // Action
        ServiceResult approved = context.listingService().approve(listing.getId(), ADMIN);

        // Expected: A3, nothing goes live on behalf of an account that can no longer sign in
        assertFalse(approved.isSuccess());
        assertTrue(approved.getMessage().contains(SELLER), approved.getMessage());
        assertTrue(approved.getMessage().contains("deactivated"), approved.getMessage());
        assertEquals(ListingStatus.PENDING_REVIEW,
                listings.findById(listing.getId()).orElseThrow().getStatus());

        // Action: the decision that is still available
        ServiceResult rejected = context.listingService()
                .reject(listing.getId(), ADMIN, "Photos are unclear.");

        // Expected: a rejected entry is not on the marketplace either, so rejecting stays possible
        assertTrue(rejected.isSuccess(), rejected.getMessage());
        assertEquals(ListingStatus.REJECTED,
                listings.findById(listing.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("A rejection without a reason is refused, and with one it is stored")
    void reject_requiresAReason() {
        // Input
        Listing listing = pendingListing("Mini Fridge");
        ListingService service = context.listingService();

        // Action: no reason
        ServiceResult refused = service.reject(listing.getId(), ADMIN, "   ");

        // Expected: nothing changed yet
        assertFalse(refused.isSuccess());
        assertEquals("A reason is required.", refused.getMessage());
        assertEquals(ListingStatus.PENDING_REVIEW,
                listings.findById(listing.getId()).orElseThrow().getStatus());

        // Action: with a reason
        ServiceResult accepted = service.reject(listing.getId(), ADMIN, "Photos do not show the item.");

        // Expected
        assertTrue(accepted.isSuccess(), accepted.getMessage());
        Listing stored = listings.findById(listing.getId()).orElseThrow();
        assertEquals(ListingStatus.REJECTED, stored.getStatus());
        assertEquals("Photos do not show the item.", stored.getRejectionReason());

        // Expected: BR-19, the seller is told, and the notice repeats the reason that was stored
        String notice = context.notificationService().forUser(SELLER).stream()
                .filter(n -> "Listing rejected".equals(n.getTitle()))
                .map(Notification::getMessage)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the seller is not told about the rejection"));
        assertTrue(notice.contains("Photos do not show the item."), notice);
        assertTrue(notice.contains("Mini Fridge"), notice);
    }

    // --- takedown (BR-23 / BR-29) ---------------------------------------------------------------

    @Test
    @DisplayName("A takedown declines offers, cancels deals, actions reports and notifies the parties")
    void takeDown_settlesEverythingThatDependedOnTheListing() {
        // Input: a live listing with one open offer, one running deal and one open report
        Listing listing = liveListing("IKEA Desk Lamp");
        Offer offer = openOffer(listing);
        Deal deal = runningDeal(listing);
        ListingReport report = openReport(listing);
        User secondBuyer = new User("bob", "Bob Wong", "password1", UserRole.BUYER);
        users.insert(secondBuyer);

        // Action
        ServiceResult result = context.listingService()
                .takeDown(listing.getId(), "Listing breaks the platform rules.", ADMIN);

        // Expected: one transaction, every row settled
        assertTrue(result.isSuccess(), result.getMessage());
        assertEquals(ListingStatus.REMOVED, listings.findById(listing.getId()).orElseThrow().getStatus());
        assertEquals(OfferStatus.DECLINED, offers.findById(offer.getId()).orElseThrow().getStatus());
        assertEquals(DealStatus.CANCELLED, deals.findById(deal.getId()).orElseThrow().getStatus());
        assertEquals(ListingReportStatus.ACTIONED,
                reports.findById(report.getId()).orElseThrow().getStatus());
        assertTrue(hasNotification(SELLER, "Listing removed"), "the seller is told");
        assertTrue(hasNotification(BUYER, "Listing removed"), "the buyer with an open offer is told");
    }

    @Test
    @DisplayName("A taken-down listing cannot be taken down twice")
    void takeDown_refusesAListingThatIsAlreadyRemoved() {
        // Input
        Listing listing = liveListing("Graphing Calculator");
        ListingService service = context.listingService();
        service.takeDown(listing.getId(), "Wrong category.", ADMIN);

        // Action
        ServiceResult second = service.takeDown(listing.getId(), "Wrong category.", ADMIN);

        // Expected
        assertFalse(second.isSuccess());
        assertTrue(second.getMessage().contains("Removed"), second.getMessage());
    }

    // --- permanent deletion of a listing (BR-24) ------------------------------------------------

    @Test
    @DisplayName("A listing with a deal cannot be deleted permanently")
    void deletePermanently_refusesAListingWithTradingHistory() {
        // Input
        Listing listing = liveListing("Mini Fridge");
        runningDeal(listing);

        // Action
        ServiceResult result = context.listingService()
                .deletePermanently(listing.getId(), listing.getTitle(), ADMIN);

        // Expected
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("Deal"), result.getMessage());
        assertTrue(listings.findById(listing.getId()).isPresent());
    }

    @Test
    @DisplayName("The refusal the screen shows names the deal and the alternative to deleting")
    void deletionRefusal_offersTheTakedownInstead() {
        // Input
        Listing listing = liveListing("Mini Fridge");
        runningDeal(listing);

        // Action
        Optional<String> refusal = context.listingService().deletionRefusal(listing.getId());

        // Expected: the blocker and the action that is available instead, in one paragraph
        assertTrue(refusal.isPresent());
        assertTrue(refusal.get().contains("Deal"), refusal.get());
        assertTrue(refusal.get().contains("Take the listing down instead"), refusal.get());

        // Expected: a listing nobody touched has nothing to say
        Listing clean = liveListing("Old Notes");
        assertTrue(context.listingService().deletionRefusal(clean.getId()).isEmpty());
    }

    @Test
    @DisplayName("A listing nobody touched is deleted when the title is typed, and the seller is told")
    void deletePermanently_removesACleanListing() {
        // Input
        Listing listing = liveListing("Old Notes");

        // Action: wrong title first
        ServiceResult wrongTitle = context.listingService()
                .deletePermanently(listing.getId(), "Something else", ADMIN);

        // Expected
        assertFalse(wrongTitle.isSuccess());
        assertTrue(listings.findById(listing.getId()).isPresent());

        // Action: the exact title
        ServiceResult result = context.listingService()
                .deletePermanently(listing.getId(), listing.getTitle(), ADMIN);

        // Expected
        assertTrue(result.isSuccess(), result.getMessage());
        assertTrue(listings.findById(listing.getId()).isEmpty());
        assertTrue(hasNotification(SELLER, "Listing deleted"));
    }

    // --- seller submission and withdrawal (3.1.6, BR-24) ---------------------------------------

    @Test
    @DisplayName("A submission without a seller id takes it from the username and joins the queue")
    void submitForReview_queuesTheSubmissionAndTellsTheAdministrators() {
        // Input: the seller's form knows the username from the session, not the identifier
        Listing listing = draft("Calculus Textbook");
        listing.setSellerId(null);

        // Action
        ServiceResult result = context.listingService().submitForReview(listing);

        // Expected: 9.3.12 the row needs both, and "my listings" reads by the identifier
        assertTrue(result.isSuccess(), result.getMessage());
        Listing stored = listings.findById(listing.getId()).orElseThrow();
        assertEquals(ListingStatus.PENDING_REVIEW, stored.getStatus());
        assertEquals(seller.getId(), stored.getSellerId());
        assertEquals(1, context.listingService().pendingListings().size(), "3.2 has one item to review");
        assertTrue(hasNotification(ADMIN, "New listing submitted"), "the administrators are told");
    }

    @Test
    @DisplayName("A seller withdraws an own listing, and no buyer is told about it")
    void withdrawBySeller_deletesAnOwnListing() {
        // Input
        Listing listing = liveListing("Calculus Textbook");

        // Action
        ServiceResult result = context.listingService().withdrawBySeller(listing.getId(), SELLER);

        // Expected: a withdrawal asks for no reason and reaches no buyer, unlike a takedown
        assertTrue(result.isSuccess(), result.getMessage());
        assertTrue(listings.findById(listing.getId()).isEmpty());
        assertFalse(hasNotification(BUYER, "Listing removed"), "only a takedown tells the buyers");
    }

    @Test
    @DisplayName("Another account's listing cannot be withdrawn")
    void withdrawBySeller_refusesAListingOfAnotherAccount() {
        // Input
        Listing listing = liveListing("Calculus Textbook");

        // Action: the buyer asks to withdraw the seller's listing
        ServiceResult result = context.listingService().withdrawBySeller(listing.getId(), BUYER);

        // Expected
        assertFalse(result.isSuccess());
        assertEquals("This listing belongs to another account.", result.getMessage());
        assertTrue(listings.findById(listing.getId()).isPresent(), "the listing is untouched");
    }

    @Test
    @DisplayName("A listing with a waiting offer cannot be withdrawn, and the offer is named")
    void withdrawBySeller_refusesAListingWithAnOpenOffer() {
        // Input
        Listing listing = liveListing("Calculus Textbook");
        openOffer(listing);

        // Action
        ServiceResult result = context.listingService().withdrawBySeller(listing.getId(), SELLER);

        // Expected: BR-24, the same guard as a permanent deletion
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("Offer"), result.getMessage());
        assertTrue(listings.findById(listing.getId()).isPresent());
    }

    @Test
    @DisplayName("A listing with a deal cannot be withdrawn, and the deal is named")
    void withdrawBySeller_refusesAListingWithADeal() {
        // Input
        Listing listing = liveListing("Calculus Textbook");
        runningDeal(listing);

        // Action
        ServiceResult result = context.listingService().withdrawBySeller(listing.getId(), SELLER);

        // Expected
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("Deal"), result.getMessage());
        assertTrue(listings.findById(listing.getId()).isPresent());
    }

    // --- account deletion (BR-27) --------------------------------------------------------------

    @Test
    @DisplayName("An account with a live listing cannot be deleted, and the blocker is named")
    void deleteAccount_refusesWhileARecordBlocksIt() {
        // Input: the seller owns a live listing
        liveListing("Calculus Textbook");

        // Action
        ServiceResult result = context.userService().deleteAccount(ADMIN, SELLER, SELLER);

        // Expected
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("Listing"), result.getMessage());
        assertTrue(users.findByUsername(SELLER).isPresent(), "the account is untouched");
        assertTrue(audits.getAllEntries().isEmpty(), "no audit entry for a refused deletion");
    }

    @Test
    @DisplayName("A clean account is deleted with its notifications and offers, and audited")
    void deleteAccount_removesTheAccountAndItsBoard() {
        // Input: a listing in a settled state, plus a notification and a declined offer
        Listing listing = liveListing("Desk Lamp");
        context.listingService().takeDown(listing.getId(), "Damaged.", ADMIN);
        context.notificationService().send(SELLER, "Listing removed", "Your listing was removed.",
                NotificationCategory.LISTING);
        Offer declined = openOffer(listing);
        declined.setStatus(OfferStatus.DECLINED);
        offers.update(declined);

        // Action
        ServiceResult result = context.userService().deleteAccount(ADMIN, SELLER, SELLER);

        // Expected
        assertTrue(result.isSuccess(), result.getMessage());
        assertTrue(users.findByUsername(SELLER).isEmpty(), "the account is gone");
        assertTrue(context.notificationService().forUser(SELLER).isEmpty(), "its board is gone");
        assertTrue(offers.getOffersForUserId(seller.getId()).isEmpty(), "its offers are gone");
        assertEquals(1, audits.getAllEntries().size(), "one audit entry records the deletion");
        assertEquals("Account deleted", audits.getAllEntries().get(0).getAction());
        assertEquals(ADMIN, audits.getAllEntries().get(0).getActorUsername());
    }

    // --- reviews (3.8, BR-28) ------------------------------------------------------------------

    @Test
    @DisplayName("Hiding a review takes it out of the average, restoring puts it back")
    void hideReview_recalculatesTheAverage() {
        // Input: two visible reviews, one of them 3 stars and one 5 stars
        Review five = review(5, "Great seller.");
        Review three = review(3, "Slow reply.");
        ReviewService service = context.reviewService();

        // Expected: 4.0 over 2 reviews
        assertEquals(4.0, users.findByUsername(SELLER).orElseThrow().getAverageRating(), 0.001);
        assertEquals(2, users.findByUsername(SELLER).orElseThrow().getRatingCount());

        // Action
        ServiceResult hidden = service.hide(three.getId(), "Abusive wording.", ADMIN);

        // Expected: 5.0 over 1 review
        assertTrue(hidden.isSuccess(), hidden.getMessage());
        assertEquals(5.0, users.findByUsername(SELLER).orElseThrow().getAverageRating(), 0.001);
        assertEquals(1, users.findByUsername(SELLER).orElseThrow().getRatingCount());
        assertTrue(reviews.findById(three.getId()).orElseThrow().isHidden());

        // Action
        ServiceResult restored = service.restore(three.getId(), ADMIN);

        // Expected: 4.0 over 2 reviews again
        assertTrue(restored.isSuccess(), restored.getMessage());
        assertEquals(4.0, users.findByUsername(SELLER).orElseThrow().getAverageRating(), 0.001);
        assertNull(reviews.findById(three.getId()).orElseThrow().getHiddenReason());
        assertTrue(five.getId() != null);
    }

    @Test
    @DisplayName("Hiding a review twice is refused, and hiding needs a reason")
    void hideReview_refusesAnAlreadyHiddenReview() {
        // Input
        Review review = review(4, "Fine.");
        ReviewService service = context.reviewService();
        service.hide(review.getId(), "Contains a phone number.", ADMIN);

        // Action: the same review again, and a visible one with a blank reason
        ServiceResult again = service.hide(review.getId(), "Contains a phone number.", ADMIN);
        ServiceResult noReason = service.hide(review(5, "Great.").getId(), "   ", ADMIN);

        // Expected
        assertFalse(again.isSuccess());
        assertTrue(again.getMessage().contains("already hidden"), again.getMessage());
        assertEquals("A reason is required.", noReason.getMessage());
    }

    // --- reports (3.9, BR-13, BR-29) -----------------------------------------------------------

    @Test
    @DisplayName("A second open report about the same listing is refused")
    void report_refusesASecondOpenReport() {
        // Input
        Listing listing = liveListing("Fake Textbook");
        ReportService service = context.reportService();
        ServiceResult first = service.report(BUYER, listing.getId(), "The photos are of another item.");

        // Action
        ServiceResult second = service.report(BUYER, listing.getId(), "Still the same problem.");

        // Expected
        assertTrue(first.isSuccess(), first.getMessage());
        assertFalse(second.isSuccess());
        assertTrue(second.getMessage().contains("already"), second.getMessage());
        assertEquals(1, service.openReports().size());
        assertTrue(hasNotification(ADMIN, "New report"), "the administrators are told");
    }

    @Test
    @DisplayName("Dismissing a report leaves the listing alone and tells the buyer")
    void dismiss_leavesTheListingUntouched() {
        // Input
        Listing listing = liveListing("Suspicious Charger");
        ReportService service = context.reportService();
        service.report(BUYER, listing.getId(), "Looks stolen.");
        ListingReport report = service.openReports().get(0);

        // Action
        ServiceResult result = service.dismiss(report.getId(), ADMIN);

        // Expected
        assertTrue(result.isSuccess(), result.getMessage());
        assertEquals(ListingReportStatus.DISMISSED,
                reports.findById(report.getId()).orElseThrow().getStatus());
        assertEquals(ListingStatus.LIVE, listings.findById(listing.getId()).orElseThrow().getStatus());
        assertTrue(hasNotification(BUYER, "Report dismissed"));
    }

    // --- listing entry on behalf of a seller (BR-22) --------------------------------------------

    @Test
    @DisplayName("A listing added for a buyer is refused; for an active seller it goes live at once")
    void createOnBehalf_requiresAnActiveSeller() {
        // Input
        ListingService service = context.listingService();

        // Action: the buyer is not a seller
        ServiceResult wrongRole = service.createOnBehalf(BUYER, draft("Spare Monitor"), ADMIN);

        // Expected
        assertFalse(wrongRole.isSuccess());
        assertTrue(wrongRole.getMessage().contains("not a seller"), wrongRole.getMessage());

        // Action
        Listing draft = draft("Spare Monitor");
        ServiceResult result = service.createOnBehalf(SELLER, draft, ADMIN);

        // Expected: live at once, with the administrator recorded as author and approver
        assertTrue(result.isSuccess(), result.getMessage());
        Listing stored = listings.findById(draft.getId()).orElseThrow();
        assertEquals(ListingStatus.LIVE, stored.getStatus());
        assertTrue(stored.isCreatedByAdmin());
        assertEquals(ADMIN, stored.getCreatedBy());
        assertEquals(ADMIN, stored.getReviewedBy());
        assertTrue(hasNotification(SELLER, "Listing added for you"));
    }

    // --- accounts (3.3, BR-2, BR-18) ------------------------------------------------------------

    @Test
    @DisplayName("Registration refuses a taken username and an administrator role")
    void register_checksTheUsernameAndTheRole() {
        // Input
        UserService service = context.userService();

        // Action
        ServiceResult duplicate = service.register("Charlie", "Someone Else", "password1", "password1",
                UserRole.BUYER);
        ServiceResult admin = service.register("newadmin", "New Admin", "password1", "password1",
                UserRole.ADMIN);

        // Expected
        assertFalse(duplicate.isSuccess());
        assertEquals("Username already taken.", duplicate.getMessage());
        assertFalse(admin.isSuccess());
        assertTrue(users.findByUsername("newadmin").isEmpty());
    }

    @Test
    @DisplayName("A registered account can sign in, and stops being able to once deactivated")
    void registerAndDeactivate_changeWhoCanSignIn() {
        // Input
        UserService usersService = context.userService();
        ServiceResult registered = usersService.register("diana", "Diana Ng", "Password1", "Password1",
                UserRole.SELLER);

        // Expected: registration stores the account in lower case and it can sign in
        assertTrue(registered.isSuccess(), registered.getMessage());
        assertTrue(context.authService()
                .authenticate("Diana", "Password1", UserRole.SELLER).isSuccess());
        assertTrue(context.notificationService().forUser("diana").stream()
                .anyMatch(n -> n.getCategory() == NotificationCategory.ACCOUNT));

        // Action
        ServiceResult deactivated = usersService.deactivate("diana");

        // Expected
        assertTrue(deactivated.isSuccess(), deactivated.getMessage());
        assertEquals(AuthService.Status.INACTIVE_ACCOUNT,
                context.authService().authenticate("diana", "Password1", UserRole.SELLER).getStatus());

        // Action: deactivating twice is refused (BR-20)
        assertFalse(usersService.deactivate("diana").isSuccess());
        assertTrue(usersService.activate("diana").isSuccess());
    }

    // --- reads the admin portal makes (3.5, 3.6) -----------------------------------------------

    @Test
    @DisplayName("The board is read whole or by category, and a blank recipient writes nothing")
    void notifications_areReadByCategoryAndIgnoredForABlankName() {
        // Input: two categories on one board, plus one send with no recipient
        context.notificationService().send(BUYER, "Listing approved", "'Desk Lamp' is live.",
                NotificationCategory.LISTING);
        context.notificationService().send(BUYER, "Account updated", "Your details were saved.",
                NotificationCategory.ACCOUNT);
        context.notificationService().send("  ", "Nobody", "No recipient.", NotificationCategory.LISTING);

        // Action + Expected: 1.2.18, the filter keeps one category and a null one keeps every row
        assertEquals(2, context.notificationService().forUser(BUYER).size());
        assertEquals(1, context.notificationService().forUser(BUYER, NotificationCategory.ACCOUNT).size());
        assertEquals(2, context.notificationService().forUser(BUYER, null).size());
        assertEquals(2, context.notificationService().countUnread(BUYER));
        assertTrue(context.notificationService().forUser("nobody").isEmpty(),
                "a blank recipient is a no-op, not a row for a nameless account");
    }

    @Test
    @DisplayName("A deal is read from either side and on its listing, and no id means no deal")
    void deals_areReadFromEitherSideAndOnTheirListing() {
        // Input
        Listing listing = liveListing("Calculus Textbook");
        Deal deal = runningDeal(listing);
        DealService service = context.dealService();

        // Action + Expected: 3.3.4, a deal counts on both sides of it
        assertEquals(1, service.allDeals().size());
        assertEquals(1, service.forUser(buyer.getId()).size());
        assertEquals(1, service.forUser(seller.getId()).size());
        assertEquals(1, service.forListing(listing.getId()).size());
        assertEquals(0, service.countFinishedForUser(buyer.getId()), "a running deal is not finished");
        assertTrue(service.find(deal.getId()).isPresent());
        assertTrue(service.find(null).isEmpty(), "no id is answered without a query");
    }

    @Test
    @DisplayName("The deal filter is forwarded unchanged, and a review is read from its own deal")
    void deals_filterAndReviewAreReadThroughTheService() {
        // Input: one bought deal and one lent deal, and a review attached to the first only
        Listing bought = liveListing("Calculus Textbook");
        Deal sold = runningDeal(bought);
        Listing lent = liveListing("Desk Lamp");
        Deal borrowed = runningDeal(lent);
        borrowed.setDealType(ListingType.LEND);
        deals.update(borrowed);

        Review review = new Review();
        review.setSellerId(seller.getId());
        review.setSellerUsername(seller.getUsername());
        review.setBuyerId(buyer.getId());
        review.setBuyerUsername(buyer.getUsername());
        review.setDealId(sold.getId());
        review.setListingTitle(bought.getTitle());
        review.setRating(4);
        review.setComment("As described.");
        reviews.insert(review);

        // Expected: 3.5.3, the screens filter through the service rather than the repository (4.1)
        DealService dealsRead = context.dealService();
        assertEquals(1, dealsRead.filtered(ListingType.SELL, null, null, null, null, null, null).size());
        assertEquals(1, dealsRead.filtered(null, DealStatus.IN_PROGRESS, null, null, null, null,
                "Textbook").size(), "the keyword reaches the title through the forwarding");
        assertEquals(2, dealsRead.filtered(null, null, buyer.getId(), null, null, null, null).size(),
                "a null id in the other slots means any");

        // Expected: 3.5.5, a review is read from the deal it belongs to, and only from that one
        assertEquals(1, context.reviewService().forDeal(sold.getId()).size());
        assertEquals(0, context.reviewService().forDeal(borrowed.getId()).size(),
                "the other deal carries no review");
        assertTrue(context.reviewService().forDeal(null).isEmpty(),
                "no id is answered without a query");
    }

    @Test
    @DisplayName("Changing a deal status stamps the trade and appends exactly one transition")
    void recordStatus_movesTheDealAndKeepsItsHistory() {
        // Input
        Listing listing = liveListing("Calculus Textbook");
        Deal deal = runningDeal(listing);
        DealService service = context.dealService();

        // Action
        service.recordStatus(deal.getId(), DealStatus.COMPLETED, ADMIN);

        // Expected: the deal row and the transition move together (9.5.9), and closing the trade
        // stamps the completion time, which is what the record of 3.5 prints as its second date.
        Deal stored = deals.findById(deal.getId()).orElseThrow();
        assertEquals(DealStatus.COMPLETED, stored.getStatus());
        assertNotNull(stored.getCompletedAt(), "a closed trade carries the time it closed");
        List<DealStatusChange> history = service.historyFor(deal.getId());
        assertEquals(1, history.size());
        assertEquals(DealStatus.COMPLETED, history.get(0).getStatus());
        assertEquals(ADMIN, history.get(0).getActorUsername());

        // Expected: reporting the status the deal already holds is not a second transition, so a
        // flow that confirms the same handover twice does not leave two identical rows behind.
        service.recordStatus(deal.getId(), DealStatus.COMPLETED, ADMIN);
        assertEquals(1, service.historyFor(deal.getId()).size());
    }

    @Test
    @DisplayName("Changing a deal that is not there is a programming error, and writes nothing")
    void recordStatus_refusesAnUnknownDeal() {
        // Action + Expected: the screens of this round cannot create or lose a deal, so a missing row
        // is a wiring mistake rather than a refusal to phrase for the user.
        assertThrows(IllegalArgumentException.class,
                () -> context.dealService().recordStatus("D999", DealStatus.COMPLETED, ADMIN));
        assertTrue(context.dealService().allDeals().isEmpty(), "nothing was written");
        assertTrue(context.dealService().historyFor(null).isEmpty(),
                "no id is answered without a query");
    }

    // --- fixtures ------------------------------------------------------------------------------

    private Listing draft(String title) {
        Listing listing = new Listing();
        listing.setTitle(title);
        listing.setDescription("Used for one semester, no damage.");
        listing.setCategory("Electronics");
        listing.setCondition("Used");
        listing.setMeetupLocation("Library");
        listing.setType(ListingType.SELL);
        listing.setPrice(120.0);
        listing.setSellerId(seller.getId());
        listing.setSellerUsername(seller.getUsername());
        listing.setSellerFullName(seller.getFullName());
        return listing;
    }

    private Listing pendingListing(String title) {
        Listing listing = draft(title);
        ServiceResult result = context.listingService().submitForReview(listing);
        assertTrue(result.isSuccess(), result.getMessage());
        return listing;
    }

    private Listing liveListing(String title) {
        Listing listing = draft(title);
        ServiceResult result = context.listingService().createOnBehalf(SELLER, listing, ADMIN);
        assertTrue(result.isSuccess(), result.getMessage());
        return listing;
    }

    private Offer openOffer(Listing listing) {
        Offer offer = new Offer();
        offer.setListingId(listing.getId());
        offer.setListingTitle(listing.getTitle());
        offer.setBuyerId(buyer.getId());
        offer.setBuyerUsername(buyer.getUsername());
        offer.setSellerId(seller.getId());
        offer.setSellerUsername(seller.getUsername());
        offer.setKind(ListingType.SELL);
        offer.setPrice(100.0);
        offer.setStatus(OfferStatus.PENDING);
        offers.insert(offer);
        return offer;
    }

    private Deal runningDeal(Listing listing) {
        Deal deal = new Deal();
        deal.setListingId(listing.getId());
        deal.setListingTitle(listing.getTitle());
        deal.setBuyerId(buyer.getId());
        deal.setBuyerUsername(buyer.getUsername());
        deal.setSellerId(seller.getId());
        deal.setSellerUsername(seller.getUsername());
        deal.setDealType(ListingType.SELL);
        deal.setStatus(DealStatus.IN_PROGRESS);
        deals.insert(deal);
        return deal;
    }

    private ListingReport openReport(Listing listing) {
        ListingReport report = new ListingReport();
        report.setListingId(listing.getId());
        report.setListingTitle(listing.getTitle());
        report.setSellerId(seller.getId());
        report.setSellerUsername(seller.getUsername());
        report.setBuyerId(buyer.getId());
        report.setBuyerUsername(buyer.getUsername());
        report.setReason("The item does not match the photos.");
        report.setStatus(ListingReportStatus.OPEN);
        reports.insert(report);
        return report;
    }

    private Review review(int rating, String comment) {
        Review review = new Review();
        review.setSellerId(seller.getId());
        review.setSellerUsername(seller.getUsername());
        review.setBuyerId(buyer.getId());
        review.setBuyerUsername(buyer.getUsername());
        review.setListingTitle("Something");
        review.setRating(rating);
        review.setComment(comment);
        reviews.insert(review);
        context.reviewService().recalculateSellerRating(seller.getId());
        return review;
    }

    private boolean hasNotification(String username, String title) {
        List<Notification> board = context.notificationService().forUser(username);
        return board.stream().anyMatch(n -> title.equals(n.getTitle()));
    }
}
