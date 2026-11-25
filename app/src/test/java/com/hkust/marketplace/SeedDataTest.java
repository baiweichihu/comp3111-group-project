package com.hkust.marketplace;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.db.SeedData;
import com.hkust.marketplace.db.SchemaInitializer;
import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.Notification;
import com.hkust.marketplace.models.Review;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.jdbc.JdbcListingRepository;
import com.hkust.marketplace.repository.jdbc.JdbcUserRepository;
import com.hkust.marketplace.services.AuthService;
import com.hkust.marketplace.services.PhotoStore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// What these tests pin down (9.7, 9.6.2).
//
// Start-up runs three steps before any screen appears: migrate, seed if empty, wire. Two of them
// can go wrong silently:
//   - seeding a database that already has accounts would duplicate the demo data on every start;
//   - the identifiers the screenshots and the earlier notes refer to (U1..U6, L101..L105) depend on
//     the order of the inserts, not on the values, so a reordered seed renames every record.
//
// These tests use a file database in a temporary directory rather than an in-memory one, because
// the behaviour being checked is what happens across two separate opens of the same file.
@DisplayName("SeedData - start-up seeding")
class SeedDataTest {

    @TempDir
    Path directory;

    @Test
    @DisplayName("Seeding twice leaves the same six accounts")
    void seedIfEmpty_doesNotDuplicateOnASecondStart() {
        // Input: a fresh file, migrated once
        try (Database database = openMigrated()) {
            // Action
            SeedData.seedIfEmpty(database);

            // Expected
            assertEquals(6, new JdbcUserRepository(database).getAllUsers().size());

            // Action: what the second start does
            SeedData.seedIfEmpty(database);

            // Expected: unchanged
            assertEquals(6, new JdbcUserRepository(database).getAllUsers().size());
        }
    }

    @Test
    @DisplayName("The identifiers follow the insert order, so the two opens agree")
    void seedIfEmpty_assignsTheDocumentedIdentifiers() {
        // Input
        try (Database database = openMigrated()) {
            SeedData.seedIfEmpty(database);

            /* Expected: the numbers the seed hands out are the ones the notes quote. The reader
             * orders the rows its own way, so the check is on the set of identifiers and on the
             * account the seed writes first, not on the order of this list. */
            JdbcUserRepository users = new JdbcUserRepository(database);
            assertEquals(Set.of("U1", "U2", "U3", "U4", "U5", "U6"),
                    users.getAllUsers().stream().map(User::getId).collect(Collectors.toSet()));
            assertEquals("U1", users.findByUsername("admin").orElseThrow().getId(),
                    "the administrator is the first account the seed writes");

            List<Listing> listings = new JdbcListingRepository(database).getAllListings();
            assertTrue(listings.stream().anyMatch(l -> "L101".equals(l.getId())),
                    "the seeded listings must keep the numbers the screenshots show");
        }
    }

    @Test
    @DisplayName("A seeded account can sign in with the password the README lists")
    void seedIfEmpty_writesSignableAccounts() {
        // Input
        try (Database database = openMigrated()) {
            SeedData.seedIfEmpty(database);
            AuthService auth = new AuthService(new JdbcUserRepository(database));

            // Action
            AuthService.Result admin = auth.authenticate("admin", "Admin123", UserRole.ADMIN);
            AuthService.Result seller = auth.authenticate("charlie", "password1", UserRole.SELLER);

            // Expected: the seed stores the hash, not the plaintext, and sign-in works
            assertEquals(AuthService.Status.SUCCESS, admin.getStatus());
            assertEquals(AuthService.Status.SUCCESS, seller.getStatus());
        }
    }

    @Test
    @DisplayName("A seeded seller owns listings and has a notification of their own")
    void seedIfEmpty_writesTheRelatedRows() {
        // Input
        try (Database database = openMigrated()) {
            SeedData.seedIfEmpty(database);
            AppContext context = AppContext.wire(database);

            // Expected
            User charlie = context.userService().find("charlie").orElseThrow();
            assertNotNull(charlie.getId());
            assertEquals(2, context.listingService().listingsOf(charlie.getId()).size(),
                    "charlie owns the two seeded listings");

            List<Notification> board = context.notificationService().forUser("charlie");
            assertTrue(board.stream().anyMatch(n -> n.getTitle().contains("Offer")),
                    "the seed leaves the seller something on the notification board");
            assertTrue(context.listingService().pendingListings().stream()
                            .anyMatch(l -> l.getStatus() == ListingStatus.PENDING_REVIEW),
                    "the admin has one submission to review on a fresh database");

            context.stop();
        }
    }

    @Test
    @DisplayName("A fresh database already carries trades, a linked rating and open complaints")
    void seedIfEmpty_writesTheDemoTradingData() {
        // Input
        try (Database database = openMigrated()) {
            SeedData.seedIfEmpty(database);
            AppContext context = AppContext.wire(database);

            // Expected: one trade per status and per listing type, over three buyers and both
            // sellers, so the filters of 3.5 have something to narrow by whichever way they are set
            List<Deal> deals = context.dealService().allDeals();
            assertEquals(5, deals.size());
            assertEquals(Set.of(DealStatus.IN_PROGRESS, DealStatus.COMPLETED, DealStatus.RETURNED,
                            DealStatus.CANCELLED),
                    deals.stream().map(Deal::getStatus).collect(Collectors.toSet()));
            assertEquals(Set.of(ListingType.SELL, ListingType.LEND, ListingType.GIVEAWAY),
                    deals.stream().map(Deal::getDealType).collect(Collectors.toSet()));
            assertEquals(3, deals.stream().map(Deal::getBuyerUsername).distinct().count(),
                    "three buyers, so the filter is not a single name");
            assertEquals(2, deals.stream().map(Deal::getSellerUsername).distinct().count());

            // Expected: each trade records how it reached its status, because 3.5.5 prints that
            for (Deal deal : deals) {
                assertFalse(context.dealService().historyFor(deal.getId()).isEmpty(),
                        "every seeded trade has at least the state it was opened in");
            }
            Deal completed = deals.stream().filter(d -> d.getStatus() == DealStatus.COMPLETED)
                    .findFirst().orElseThrow();
            assertEquals(2, context.dealService().historyFor(completed.getId()).size(),
                    "a finished trade shows both the state it opened in and the one it ended in");

            // Expected: one rating belongs to a trade, and the complaint queue is not empty
            assertTrue(context.reviewService().allReviews().stream()
                            .anyMatch(r -> r.getDealId() != null),
                    "so the detail of 3.5.5 has a rating to show against its trade");
            assertEquals(3, context.reportService().openReports().size(),
                    "the admin has complaints to decide on a fresh database");

            // Expected: one hidden rating beside the visible ones, so the overview of 3.8 offers a
            // RESTORE on a fresh database (4.7.3)
            List<Review> ratings = context.reviewService().allReviews();
            assertTrue(ratings.stream().anyMatch(Review::isHidden),
                    "3.8 needs a hidden rating to restore");
            User diana = context.userService().find("diana").orElseThrow();
            assertTrue(context.reviewService().visibleForSeller(diana.getId()).stream()
                            .noneMatch(Review::isHidden),
                    "a hidden rating never reaches the seller view (BR-28)");

            // Expected: the admin board carries the complaints, with the record a click opens (3.6.4)
            assertTrue(context.notificationService().forUser("admin").stream()
                            .anyMatch(n -> "report".equals(n.getTargetType())),
                    "3.6 has nothing to jump to otherwise");

            // Expected: the submission notice names the listing that awaits review, so the jump of
            // 3.6.4 reaches the review queue on a fresh database as well
            String pendingId = context.listingService().pendingListings().get(0).getId();
            assertTrue(context.notificationService().forUser("admin").stream()
                            .anyMatch(n -> "listing".equals(n.getTargetType())
                                    && pendingId.equals(n.getTargetId())),
                    "the submission notice must point at the pending listing");

            context.stop();
        }
    }

    @Test
    @DisplayName("Every seeded listing carries one stored picture")
    void seedIfEmpty_storesASamplePhotoForEveryListing() {
        try (Database database = openMigrated()) {
            // Action
            SeedData.seedIfEmpty(database);

            // Expected: one photo per listing, and the row points at a file that is really there —
            // a stored path with no file behind it would show the fallback image on every card.
            List<Listing> seeded = new JdbcListingRepository(database).getAllListings();
            assertEquals(5, seeded.size());
            for (Listing listing : seeded) {
                assertEquals(1, listing.getPhotoPaths().size(),
                        listing.getTitle() + " has nothing to show on a fresh database");
                Path stored = PhotoStore.resolve(listing.getPhotoPaths().get(0));
                assertTrue(stored != null && Files.exists(stored),
                        "the file behind " + listing.getPhotoPaths().get(0) + " is missing");
            }
        }
    }

    /* 9.11.12 The seed copies a sample picture per listing, so the photo root goes inside the
     * temporary directory rather than next to the real database. */
    private Database openMigrated() {
        TestDatabase.redirectPhotos(directory.resolve("photos"));
        Database database = Database.open(directory.resolve("marketplace.db").toString());
        new SchemaInitializer(database).migrate();
        return database;
    }
}
