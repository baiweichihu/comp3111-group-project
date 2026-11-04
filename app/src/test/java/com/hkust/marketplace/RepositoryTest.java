package com.hkust.marketplace;

import com.hkust.marketplace.db.DataAccessException;
import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.db.SchemaInitializer;
import com.hkust.marketplace.models.AuditEntry;
import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingReport;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.Notification;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.models.Offer;
import com.hkust.marketplace.models.OfferStatus;
import com.hkust.marketplace.models.Review;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.jdbc.JdbcAuditRepository;
import com.hkust.marketplace.repository.jdbc.JdbcDealRepository;
import com.hkust.marketplace.repository.jdbc.JdbcListingRepository;
import com.hkust.marketplace.repository.jdbc.JdbcNotificationRepository;
import com.hkust.marketplace.repository.jdbc.JdbcOfferRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReportRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReviewRepository;
import com.hkust.marketplace.repository.jdbc.JdbcUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Tests for the repository layer (Task 9.4, TODO 9.4.1 to 9.4.8).
//
// What these tests pin down:
//   - a stored object reads back as the object that was stored: enums, booleans, prices and both
//     kinds of timestamp survive the trip through the column types of 9.3.10 / 9.3.11;
//   - an account read back carries its stored hash and is not hashed a second time (9.8.2);
//   - listings come back with their photos, in order, and an edit replaces the set;
//   - the filters of 3.5 / 3.7 / 3.8 combine their optional conditions with AND;
//   - the two review reads differ by exactly the hidden reviews (BR-28);
//   - an open report blocks a second one from the same buyer (BR-13), which is the index doing the
//     work rather than the service;
//   - identifiers keep their prefixes, so L101 / D501 / R1 / N1 / O1 / RP1 / AU1 still appear.
//
// Fixtures: one in-memory database per test, migrated and carrying a seller and a buyer, so no test
// shares state with another.
//
// Running:
//   cd app
//   .\mvnw.cmd test
@DisplayName("Repositories - round trips, filters and the rules the tables enforce")
class RepositoryTest {

    private Database database;
    private JdbcUserRepository users;
    private JdbcListingRepository listings;
    private JdbcDealRepository deals;
    private JdbcOfferRepository offers;
    private JdbcReviewRepository reviews;
    private JdbcNotificationRepository notifications;
    private JdbcReportRepository reports;
    private JdbcAuditRepository audits;

    private User seller;
    private User buyer;

    @BeforeEach
    void openDatabase() {
        database = Database.openUrl("jdbc:sqlite:file:" + UUID.randomUUID() + "?mode=memory&cache=shared");
        new SchemaInitializer(database).migrate();
        users = new JdbcUserRepository(database);
        listings = new JdbcListingRepository(database);
        deals = new JdbcDealRepository(database);
        offers = new JdbcOfferRepository(database);
        reviews = new JdbcReviewRepository(database);
        notifications = new JdbcNotificationRepository(database);
        reports = new JdbcReportRepository(database);
        audits = new JdbcAuditRepository(database);

        seller = new User("Seller1", "Seller One", "Password1", UserRole.SELLER);
        seller.setBio("Sells textbooks.");
        seller.setPreferredMeetup("Library");
        seller.setAverageRating(4.5);
        seller.setRatingCount(2);
        users.insert(seller);

        buyer = new User("Buyer1", "Buyer One", "Password1", UserRole.BUYER);
        buyer.setResidenceHall("Hall 3");
        users.insert(buyer);
    }

    @AfterEach
    void closeDatabase() {
        database.close();
    }

    // --- accounts ------------------------------------------------------------------------------

    @Test
    @DisplayName("An account reads back with every column intact and its own hash")
    void users_roundTrip() {
        // Action
        User stored = users.findByUsername("  BUYER1 ").orElseThrow();

        // Expected: 1.2.3 the name is stored and matched in lower case.
        assertEquals("buyer1", stored.getUsername());
        assertEquals("Buyer One", stored.getFullName());
        assertEquals(UserRole.BUYER, stored.getRole());
        assertEquals("Hall 3", stored.getResidenceHall());
        assertTrue(stored.isActive());
        assertNotNull(stored.getId(), "the identifier is assigned on insert");
        assertNotNull(stored.getCreatedAt());

        // 9.8.2 the hash must come back as it went in, not hashed a second time.
        assertEquals(buyer.getPasswordHash(), stored.getPasswordHash(),
                "reading an account must not re-hash the stored hash");
    }

    @Test
    @DisplayName("The seller's rating columns survive, and roles filter")
    void users_keepTheRatingColumnsAndFilterByRole() {
        User storedSeller = users.findById(seller.getId()).orElseThrow();

        assertEquals(4.5, storedSeller.getAverageRating(), 0.0001);
        assertEquals(2, storedSeller.getRatingCount());
        assertEquals(1, users.getUsersByRole(UserRole.SELLER).size());
        assertEquals(1, users.getUsersByRole(UserRole.BUYER).size());
        assertEquals(2, users.countAllUsers());
    }

    @Test
    @DisplayName("A write back reaches the row, and an unknown id is reported rather than ignored")
    void users_updateAndReportMissingRows() {
        // Action
        seller.setFullName("Seller Renamed");
        seller.setAverageRating(3.0);
        seller.setRatingCount(7);
        users.update(seller);

        // Expected
        User stored = users.findById(seller.getId()).orElseThrow();
        assertEquals("Seller Renamed", stored.getFullName());
        assertEquals(3.0, stored.getAverageRating(), 0.0001);
        assertEquals(7, stored.getRatingCount());

        User ghost = new User("ghost", "Ghost", "Password1", UserRole.BUYER);
        ghost.setId("U404");
        assertThrows(DataAccessException.class, () -> users.update(ghost),
                "a write that touches no row is a failure, not a silent no-op");
    }

    // --- listings and photos -------------------------------------------------------------------

    @Test
    @DisplayName("A listing keeps its photos in order, and an edit replaces the set")
    void listings_keepTheirPhotosInOrder() {
        // Input
        Listing listing = newListing("Calculus Textbook", ListingStatus.LIVE);
        listing.setPhotoPaths(List.of("a.png", "b.png", "c.png"));

        // Action
        listings.insert(listing);
        Listing stored = listings.findById(listing.getId()).orElseThrow();

        // Expected
        assertEquals(List.of("a.png", "b.png", "c.png"), stored.getPhotoPaths());
        assertEquals(ListingStatus.LIVE, stored.getStatus());
        assertEquals(ListingType.SELL, stored.getType());
        assertEquals(180.0, stored.getPrice(), 0.0001);

        // An edit replaces the whole set, reordering included.
        stored.setPhotoPaths(List.of("c.png", "a.png"));
        listings.update(stored);
        assertEquals(List.of("c.png", "a.png"),
                listings.findById(listing.getId()).orElseThrow().getPhotoPaths());
    }

    @Test
    @DisplayName("Listings carry their photos when they come back as a list too")
    void listings_carryPhotosInListQueries() {
        Listing first = newListing("First", ListingStatus.LIVE);
        first.setPhotoPaths(List.of("one.png"));
        Listing second = newListing("Second", ListingStatus.LIVE);
        second.setPhotoPaths(List.of("two.png"));
        listings.insert(first);
        listings.insert(second);

        List<Listing> live = listings.getLiveListings();

        assertEquals(2, live.size());
        assertTrue(live.stream().allMatch(listing -> !listing.getPhotoPaths().isEmpty()),
                "a card shows a thumbnail, so no listing may arrive without its photos");
    }

    @Test
    @DisplayName("The listing filter combines its conditions with AND")
    void listings_filterCombinesConditions() {
        // Input
        Listing textbook = newListing("Calculus Textbook", ListingStatus.LIVE);
        Listing lamp = newListing("Desk Lamp", ListingStatus.LIVE);
        lamp.setCategory("Furniture");
        Listing pending = newListing("Mini Fridge", ListingStatus.PENDING_REVIEW);
        listings.insert(textbook);
        listings.insert(lamp);
        listings.insert(pending);

        // Action + Expected
        assertEquals(3, listings.getAllListings().size());
        assertEquals(1, listings.getPendingListings().size());
        assertEquals(ListingStatus.PENDING_REVIEW, listings.getPendingListings().get(0).getStatus());

        assertEquals(2, listings.getListingsFiltered(ListingStatus.LIVE, null, null, null, null).size());
        assertEquals(1, listings.getListingsFiltered(null, null, "Furniture", null, null).size());
        assertEquals(1, listings.getListingsFiltered(ListingStatus.LIVE, null, null,
                seller.getId(), "calculus").size());
        assertEquals(0, listings.getListingsFiltered(ListingStatus.LIVE, null, "Furniture", null, "calculus").size(),
                "conditions are ANDed, not ORed");

        long liveCount = listings.countListingsBySellerId(seller.getId(), ListingStatus.LIVE);
        assertEquals(2, liveCount);
        assertEquals(3, listings.countListingsBySellerId(seller.getId(), null));
    }

    @Test
    @DisplayName("The view counter of a listing goes up by one per call")
    void listings_countViews() {
        Listing listing = newListing("Counted", ListingStatus.LIVE);
        listings.insert(listing);

        listings.incrementViewCount(listing.getId());
        listings.incrementViewCount(listing.getId());

        assertEquals(2, listings.findById(listing.getId()).orElseThrow().getViewCount());
    }

    // --- deals and offers ----------------------------------------------------------------------

    @Test
    @DisplayName("A finished deal counts on both sides, and reads back as COMPLETED")
    void deals_countFinishedOnEitherSide() {
        // Input
        Deal deal = new Deal();
        deal.setListingId("L101");
        deal.setListingTitle("Calculus Textbook");
        deal.setBuyerId(buyer.getId());
        deal.setBuyerUsername("buyer1");
        deal.setSellerId(seller.getId());
        deal.setSellerUsername("seller1");
        deal.setDealType(ListingType.SELL);
        deal.setStatus(DealStatus.COMPLETED);
        deal.setOfferPrice(160.0);
        deal.setBorrowStart(LocalDate.of(2026, 11, 1));
        deal.setCompletedAt(deal.getCreatedAt());
        deal.setRated(true);

        // Action
        deals.insert(deal);
        Deal stored = deals.findById(deal.getId()).orElseThrow();

        // Expected
        assertEquals(DealStatus.COMPLETED, stored.getStatus());
        assertEquals(LocalDate.of(2026, 11, 1), stored.getBorrowStart());
        assertTrue(stored.isRated());
        assertEquals(1, deals.countFinishedDealsForUserId(buyer.getId()));
        assertEquals(1, deals.countFinishedDealsForUserId(seller.getId()),
                "3.3.2 counts a finished trade on either side");
        assertEquals(1, deals.getDealsForUserId(buyer.getId()).size());
        assertEquals(1, deals.getDealsForBuyerId(buyer.getId()).size());
        assertEquals(0, deals.getDealsForBuyerId(seller.getId()).size());
    }

    @Test
    @DisplayName("Only the offers still waiting are reported as open")
    void offers_reportOnlyTheOpenOnes() {
        // Input
        offers.insert(newOffer("O-one", OfferStatus.PENDING));
        offers.insert(newOffer("O-two", OfferStatus.COUNTERED));
        offers.insert(newOffer("O-three", OfferStatus.DECLINED));

        // Action
        List<Offer> open = offers.getOpenOffersForListing("L101");

        // Expected: BR-23 declines exactly these.
        assertEquals(2, open.size());
        assertEquals(3, offers.getOffersForListing("L101").size());
        assertTrue(open.stream().allMatch(offer -> offer.getStatus().isOpen()));
    }

    // --- reviews -------------------------------------------------------------------------------

    @Test
    @DisplayName("A hidden review disappears from the seller's page and stays on the admin list")
    void reviews_hideFromTheSellerButNotFromTheAdmin() {
        // Input
        Review visible = newReview(5);
        Review hidden = newReview(1);
        hidden.setHidden(true);
        hidden.setHiddenReason("Abusive wording");
        hidden.setHiddenAt(hidden.getCreatedAt());
        hidden.setHiddenBy("admin");
        reviews.insert(visible);
        reviews.insert(hidden);

        // Action + Expected: BR-28, the two reads differ by exactly the hidden review.
        assertEquals(2, reviews.getAllReviews().size());
        assertEquals(1, reviews.getReviewsForSellerId(seller.getId()).size());
        assertEquals(2, reviews.getReviewsReceivedBySellerId(seller.getId()).size());
        assertEquals("Abusive wording", reviews.findById(hidden.getId()).orElseThrow().getHiddenReason());
        assertEquals(1, reviews.getReviewsFiltered(seller.getId(), null, 5, null, null).size());
        assertEquals(2, reviews.getReviewsWrittenByBuyerId(buyer.getId()).size());
    }

    // --- notifications -------------------------------------------------------------------------

    @Test
    @DisplayName("Notifications come newest first, and reading them is idempotent")
    void notifications_orderAndMarkRead() {
        // Input
        Notification older = notification("Older", NotificationCategory.ACCOUNT);
        older.setTimestamp(older.getTimestamp().minusDays(1));
        Notification newer = notification("Newer", NotificationCategory.SUBMISSION);
        notifications.insert(older);
        notifications.insert(newer);

        // Action + Expected
        List<Notification> all = notifications.getNotificationsFor("ADMIN");
        assertEquals(2, all.size());
        assertEquals("Newer", all.get(0).getTitle(), "newest first");
        assertEquals(2, notifications.countUnread("admin"));
        assertEquals(1, notifications.getNotificationsFor("admin", NotificationCategory.ACCOUNT).size());

        notifications.markRead(newer.getId());
        notifications.markRead(newer.getId());
        assertEquals(1, notifications.countUnread("admin"), "marking twice changes nothing");

        notifications.markAllRead("admin");
        assertEquals(0, notifications.countUnread("admin"));

        notifications.removeFor("admin");
        assertTrue(notifications.getNotificationsFor("admin").isEmpty());
    }

    // --- reports and the audit trail -----------------------------------------------------------

    @Test
    @DisplayName("One buyer may hold one open report per listing, and the database says so")
    void reports_enforceOneOpenPerBuyer() {
        // Input
        reports.insert(newReport("Misleading photos"));

        // Action + Expected
        assertTrue(reports.hasOpenReport(buyer.getId(), "L101"));
        assertEquals(1, reports.countOpenReports());
        assertEquals(1, reports.countOpenReportsForListing("L101"));
        assertEquals(1, reports.getOpenReports().size());
        assertThrows(DataAccessException.class,
                () -> reports.insert(newReport("Still misleading")),
                "BR-13, held by the partial unique index rather than by the service");
    }

    @Test
    @DisplayName("An audit entry is stored with its actor and its subject")
    void audits_keepTheTrail() {
        // Action
        audits.insert(new AuditEntry(AuditEntry.ACCOUNT_DELETED, "ghost", "admin", "listings kept"));

        // Expected
        List<AuditEntry> entries = audits.getAllEntries();
        assertEquals(1, entries.size());
        assertEquals("ghost", entries.get(0).getTarget());
        assertEquals("admin", entries.get(0).getActorUsername());
        assertTrue(entries.get(0).getId().startsWith("AU"));
    }

    // --- transactions across repositories ------------------------------------------------------

    @Test
    @DisplayName("A failure after two writes takes both back")
    void transactions_spanRepositories() {
        // Input
        int before = users.countAllUsers();

        // Action
        assertThrows(IllegalStateException.class, () -> database.inTransaction(connection -> {
            users.insert(new User("temp1", "Temp One", "Password1", UserRole.BUYER));
            listings.insert(newListing("Temp listing", ListingStatus.LIVE));
            throw new IllegalStateException("the work fails after two writes");
        }));

        // Expected: 9.5.9, a rule that fails halfway leaves nothing behind.
        assertEquals(before, users.countAllUsers());
        assertTrue(listings.getAllListings().isEmpty());
        assertFalse(users.usernameExists("temp1"));
    }

    // --- fixtures ------------------------------------------------------------------------------

    private Listing newListing(String title, ListingStatus status) {
        Listing listing = new Listing();
        listing.setTitle(title);
        listing.setDescription("A description of " + title);
        listing.setCategory("Textbooks");
        listing.setType(ListingType.SELL);
        listing.setStatus(status);
        listing.setCondition("Like New");
        listing.setPrice(180.0);
        listing.setMeetupLocation("Library");
        listing.setSellerId(seller.getId());
        listing.setSellerUsername(seller.getUsername());
        listing.setSellerFullName(seller.getFullName());
        return listing;
    }

    private Offer newOffer(String id, OfferStatus status) {
        Offer offer = new Offer();
        offer.setId(id);
        offer.setListingId("L101");
        offer.setListingTitle("Calculus Textbook");
        offer.setBuyerId(buyer.getId());
        offer.setBuyerUsername(buyer.getUsername());
        offer.setSellerId(seller.getId());
        offer.setSellerUsername(seller.getUsername());
        offer.setKind(ListingType.SELL);
        offer.setPrice(150.0);
        offer.setStatus(status);
        return offer;
    }

    private Review newReview(int rating) {
        Review review = new Review();
        review.setSellerId(seller.getId());
        review.setSellerUsername(seller.getUsername());
        review.setBuyerId(buyer.getId());
        review.setBuyerUsername(buyer.getUsername());
        review.setListingTitle("Calculus Textbook");
        review.setRating(rating);
        review.setComment("Comment for " + rating + " stars");
        return review;
    }

    private static Notification notification(String title, NotificationCategory category) {
        return new Notification("admin", title, "Body of " + title, category);
    }

    private ListingReport newReport(String reason) {
        ListingReport report = new ListingReport();
        report.setListingId("L101");
        report.setListingTitle("Calculus Textbook");
        report.setSellerId(seller.getId());
        report.setSellerUsername(seller.getUsername());
        report.setBuyerId(buyer.getId());
        report.setBuyerUsername(buyer.getUsername());
        report.setReason(reason);
        return report;
    }
}
