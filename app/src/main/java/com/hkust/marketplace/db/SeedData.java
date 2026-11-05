package com.hkust.marketplace.db;

import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.Notification;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.models.Review;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.jdbc.JdbcDealRepository;
import com.hkust.marketplace.repository.jdbc.JdbcListingRepository;
import com.hkust.marketplace.repository.jdbc.JdbcNotificationRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReviewRepository;
import com.hkust.marketplace.repository.jdbc.JdbcUserRepository;

import java.time.LocalDateTime;
import java.util.Random;

/**
 * The demo data a fresh database starts with (9.7).
 *
 * <p>The programme is reviewed against a populated interface, so an empty database is not a usable
 * start: the admin has nothing to review, the seller has nothing to manage and no account exists to
 * sign in with. This class fills the five tables the demo touches, once.
 *
 * <p><strong>Once.</strong> {@link #seedIfEmpty(Database)} counts the accounts and returns without
 * writing anything when there is already one. That is what makes it safe to call on every start-up:
 * a run that edited the data keeps its edits, and only a database with no accounts at all — a fresh
 * file, or one whose directory was deleted — is filled.
 *
 * <p>The values are those the in-memory store used, so the identifiers the screenshots and the
 * earlier documentation refer to still point at the same records: {@code U1}..{@code U5},
 * {@code L101}..{@code L105}, {@code D501}, {@code N1}..{@code N4} and {@code R1}. The order of the
 * inserts below is what produces those numbers, because {@link IdSequence} hands out one number per
 * call in the order the calls arrive. Reordering the inserts renames the records.
 *
 * <p>Passwords are written as plaintext here on purpose: the {@link User} constructor hashes them,
 * and a seed that carried ready-made hashes would have to duplicate the hashing choice (BR-4).
 *
 * <p>The whole seed runs in one transaction, so a start-up that fails half way leaves an empty
 * database rather than a partial one that the count above would then treat as already seeded.
 */
public final class SeedData {

    private static final Random POSTED_AT_OFFSETS = new Random(20261104L);

    private SeedData() {
        // Utility class: no instances.
    }

    /**
     * Fills a database that has no accounts yet.
     *
     * <p>Writes five accounts, five listings, one completed deal, four notifications and one review,
     * all in one transaction.
     *
     * @param database an open database with the schema in place
     * @return true when the seed was written, false when the database already had accounts
     */
    public static boolean seedIfEmpty(Database database) {
        JdbcUserRepository users = new JdbcUserRepository(database);
        if (users.countAllUsers() > 0) {
            return false;
        }
        JdbcListingRepository listings = new JdbcListingRepository(database);
        JdbcDealRepository deals = new JdbcDealRepository(database);
        JdbcNotificationRepository notifications = new JdbcNotificationRepository(database);
        JdbcReviewRepository reviews = new JdbcReviewRepository(database);

        database.inTransaction(connection -> {
            /* 3.1.8 The seeded admin is the only ADMIN account and the only way one comes into
             * existence: there is no admin registration (BR-18). */
            User admin = new User("admin", "HKUST Marketplace Admin", "admin123", UserRole.ADMIN);
            users.insert(admin);

            User alice = new User("alice", "Alice Chan", "password1", UserRole.BUYER);
            alice.setResidenceHall("Hall 3");
            users.insert(alice);

            User bob = new User("bob", "Bob Wong", "password1", UserRole.BUYER);
            bob.setResidenceHall("Off-campus");
            users.insert(bob);

            User charlie = new User("charlie", "Charlie Lee", "password1", UserRole.SELLER);
            charlie.setBio("Final year CSE student selling textbooks and gadgets.");
            charlie.setPreferredMeetup("Library");
            /* 9.7.3 The two rating figures are seeded as they stand rather than calculated from the
             * single review below, so that the seller list of 3.3 shows a plausible history. A
             * hiding recalculates them from the reviews that are visible, which is the behaviour of
             * BR-28; the seeded numbers are simply where that history begins. */
            charlie.setAverageRating(4.7);
            charlie.setRatingCount(12);
            users.insert(charlie);

            User diana = new User("diana", "Diana Ng", "password1", UserRole.SELLER);
            diana.setBio("Selling furniture and kitchen items before graduation.");
            diana.setPreferredMeetup("Hall 5 Lobby");
            diana.setAverageRating(4.3);
            diana.setRatingCount(8);
            users.insert(diana);

            Listing textbook = listing("Calculus Textbook (Stewart)",
                    "Barely used, 8th edition. Perfect for MATH 1013.",
                    "Textbooks", ListingType.SELL, "Like New", 180.0, null, "Library",
                    charlie, ListingStatus.LIVE);
            listings.insert(textbook);

            listings.insert(listing("MacBook Pro Charger 61W",
                    "Original Apple charger, works perfectly.",
                    "Electronics", ListingType.SELL, "Used", 250.0, null,
                    "Academic Building (LG1)", charlie, ListingStatus.LIVE));

            listings.insert(listing("IKEA Desk Lamp", "Good condition, LED bulb included.",
                    "Furniture", ListingType.GIVEAWAY, "Used", null, null, "Hall 5 Lobby",
                    diana, ListingStatus.LIVE));

            listings.insert(listing("Graphing Calculator TI-84", "Can lend for one semester.",
                    "Electronics", ListingType.LEND, "Like New", null, 90, "Student Centre",
                    diana, ListingStatus.LIVE));

            listings.insert(listing("Mini Fridge", "Works well, cleaning required.",
                    "Furniture", ListingType.SELL, "Used", 400.0, null, "Hall 2 Lobby",
                    diana, ListingStatus.PENDING_REVIEW));

            Deal completed = new Deal();
            completed.setListingId(textbook.getId());
            completed.setListingTitle(textbook.getTitle());
            completed.setBuyerId(alice.getId());
            completed.setBuyerUsername(alice.getUsername());
            completed.setSellerId(charlie.getId());
            completed.setSellerUsername(charlie.getUsername());
            completed.setDealType(ListingType.SELL);
            completed.setStatus(DealStatus.COMPLETED);
            completed.setOfferPrice(160.0);
            deals.insert(completed);

            notifications.insert(new Notification("alice", "Offer Accepted",
                    "Charlie accepted your offer of HK$160 for Calculus Textbook.",
                    NotificationCategory.OFFER));
            notifications.insert(new Notification("charlie", "New Offer Received",
                    "Alice offered HK$160 for your Calculus Textbook.",
                    NotificationCategory.OFFER));
            notifications.insert(new Notification("diana", "Listing Pending",
                    "Your Mini Fridge listing is awaiting admin review.",
                    NotificationCategory.LISTING));
            notifications.insert(new Notification("admin", "New Listing Submitted",
                    "Diana submitted 'Mini Fridge' for review.",
                    NotificationCategory.SUBMISSION));

            Review first = new Review();
            first.setSellerId(charlie.getId());
            first.setSellerUsername(charlie.getUsername());
            first.setBuyerId(bob.getId());
            first.setBuyerUsername(bob.getUsername());
            first.setListingTitle("Old Chemistry Book");
            first.setRating(5);
            first.setComment("Very smooth transaction, book in excellent condition!");
            reviews.insert(first);
        });
        return true;
    }

    private static Listing listing(String title, String description, String category, ListingType type,
                                   String condition, Double price, Integer lendingDays,
                                   String meetup, User seller, ListingStatus status) {
        Listing listing = new Listing();
        listing.setTitle(title);
        listing.setDescription(description);
        listing.setCategory(category);
        listing.setType(type);
        listing.setCondition(condition);
        listing.setPrice(price);
        listing.setLendingDays(lendingDays);
        listing.setMeetupLocation(meetup);
        listing.setSellerId(seller.getId());
        listing.setSellerUsername(seller.getUsername());
        listing.setSellerFullName(seller.getFullName());
        listing.setPostedAt(LocalDateTime.now().minusDays(POSTED_AT_OFFSETS.nextInt(10)));
        listing.setStatus(status);
        return listing;
    }
}
