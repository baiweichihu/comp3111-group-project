package com.hkust.marketplace.db;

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
import com.hkust.marketplace.models.Review;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.jdbc.JdbcDealRepository;
import com.hkust.marketplace.repository.jdbc.JdbcDealStatusHistoryRepository;
import com.hkust.marketplace.repository.jdbc.JdbcListingRepository;
import com.hkust.marketplace.repository.jdbc.JdbcNotificationRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReportRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReviewRepository;
import com.hkust.marketplace.repository.jdbc.JdbcUserRepository;
import com.hkust.marketplace.services.PhotoStore;
import com.hkust.marketplace.services.PhotoStoreException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * The demo data a fresh database starts with (9.7, 4.12).
 *
 * <p>The programme is reviewed against a populated interface, so an empty database is not a usable
 * start: the admin has nothing to review or to decide, the seller has nothing to manage and no
 * account exists to sign in with. This class fills the tables the demo touches, once.
 *
 * <p><strong>Once.</strong> {@link #seedIfEmpty(Database)} counts the accounts and returns without
 * writing anything when there is already one. That is what makes it safe to call on every start-up:
 * a run that edited the data keeps its edits, and only a database with no accounts at all — a fresh
 * file, or one whose directory was deleted — is filled.
 *
 * <p>The values are those the in-memory store used, so the identifiers the screenshots and the
 * earlier documentation refer to still point at the same records: {@code U1}..{@code U6},
 * {@code L101}..{@code L105}, {@code D501}..{@code D505}, {@code DH1}..{@code DH9},
 * {@code N1}..{@code N6}, {@code R1}..{@code R3} and {@code RP1}..{@code RP3}. The order of the
 * inserts below is what produces those numbers, because {@link IdSequence} hands out one number per
 * call in the order the calls arrive. Reordering the inserts renames the records.
 *
 * <p>The trades, the ratings and the reports carry the same demonstration purpose (4.12): the
 * record of 3.5 filters by status, by type and by date range, the detail of 3.5.5 prints the states
 * a trade went through, and the queue of 3.9 lists complaints. A single completed sale fills none of
 * those, so the seed writes one trade per status and one per listing type, with the transitions that
 * brought each of them there.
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
     * <p>Writes six accounts, five listings with one sample photo each, five deals with their
     * transitions, six notifications, three reviews and three open reports, all in one transaction.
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
        JdbcDealStatusHistoryRepository history = new JdbcDealStatusHistoryRepository(database);
        JdbcNotificationRepository notifications = new JdbcNotificationRepository(database);
        JdbcReviewRepository reviews = new JdbcReviewRepository(database);
        JdbcReportRepository reports = new JdbcReportRepository(database);

        database.inTransaction(connection -> {
            /* 3.1.8 The seeded admin is the only ADMIN account and the only way one comes into
             * existence: there is no admin registration (BR-18). The password follows BR-1 like any
             * other, so the demonstration credential is one the policy would accept. */
            User admin = new User("admin", "HKUST Marketplace Admin", "Admin123", UserRole.ADMIN);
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

            /* 4.12.1 A third buyer, so the trades below run across three accounts rather than two
             * and the deal filter of 3.5 has more than one name to narrow by. */
            User eva = new User("eva", "Eva Lam", "password1", UserRole.BUYER);
            eva.setResidenceHall("Hall 3");
            users.insert(eva);

            Listing textbook = listing("Calculus Textbook (Stewart)",
                    "Barely used, 8th edition. Perfect for MATH 1013.",
                    "Textbooks", ListingType.SELL, "Like New", 180.0, null, "Library",
                    charlie, ListingStatus.LIVE);
            listings.insert(textbook);
            attachSamplePhoto(listings, textbook, "textbook.jpg");

            Listing charger = listing("MacBook Pro Charger 61W",
                    "Original Apple charger, works perfectly.",
                    "Electronics", ListingType.SELL, "Used", 250.0, null,
                    "Academic Building (LG1)", charlie, ListingStatus.LIVE);
            listings.insert(charger);
            attachSamplePhoto(listings, charger, "charger.jpg");

            Listing lamp = listing("IKEA Desk Lamp", "Good condition, LED bulb included.",
                    "Furniture", ListingType.GIVEAWAY, "Used", null, null, "Hall 5 Lobby",
                    diana, ListingStatus.LIVE);
            listings.insert(lamp);
            attachSamplePhoto(listings, lamp, "lamp.jpg");

            Listing calculator = listing("Graphing Calculator TI-84", "Can lend for one semester.",
                    "Electronics", ListingType.LEND, "Like New", null, 90, "Student Centre",
                    diana, ListingStatus.LIVE);
            listings.insert(calculator);
            attachSamplePhoto(listings, calculator, "calculator.jpg");

            Listing fridge = listing("Mini Fridge", "Works well, cleaning required.",
                    "Furniture", ListingType.SELL, "Used", 400.0, null, "Hall 2 Lobby",
                    diana, ListingStatus.PENDING_REVIEW);
            listings.insert(fridge);
            attachSamplePhoto(listings, fridge, "fridge.jpg");

            /* 4.12.1 Five trades: one per status and one per listing type, over three buyers and
             * both sellers. The dates are relative to this run, so the date range of 3.5 always has
             * a window with something in it. A trade that ended carries the time it ended; a loan
             * also carries the days it was out. */
            LocalDateTime now = LocalDateTime.now().withNano(0);
            LocalDate today = LocalDate.now();

            Deal completedSale = deal(textbook, alice, ListingType.SELL, DealStatus.COMPLETED,
                    160.0, null, null, now.minusDays(30), now.minusDays(24));
            deals.insert(completedSale);

            Deal runningSale = deal(charger, bob, ListingType.SELL, DealStatus.IN_PROGRESS,
                    220.0, null, null, now.minusDays(9), null);
            deals.insert(runningSale);

            Deal returnedLoan = deal(calculator, bob, ListingType.LEND, DealStatus.RETURNED,
                    null, today.minusDays(21), today.minusDays(7),
                    now.minusDays(20), now.minusDays(7));
            /* 4.12.2 The buyer rated this loan, which is what the flag records. */
            returnedLoan.setRated(true);
            deals.insert(returnedLoan);

            Deal giveaway = deal(lamp, eva, ListingType.GIVEAWAY, DealStatus.COMPLETED,
                    null, null, null, now.minusDays(14), now.minusDays(12));
            deals.insert(giveaway);

            /* A cancelled loan keeps no borrow dates: the days were planned, never taken. */
            Deal cancelledLoan = deal(calculator, eva, ListingType.LEND, DealStatus.CANCELLED,
                    null, null, null, now.minusDays(5), now.minusDays(4));
            deals.insert(cancelledLoan);

            /* 9.12 Every trade records the states it went through, because the detail of 3.5.5
             * prints the timeline from this table. No account caused these transitions — they
             * happened before anybody signed in — so actor_username stays null. */
            history.insert(change(completedSale, DealStatus.IN_PROGRESS,
                    completedSale.getCreatedAt()));
            history.insert(change(completedSale, DealStatus.COMPLETED,
                    completedSale.getCompletedAt()));
            history.insert(change(runningSale, DealStatus.IN_PROGRESS, runningSale.getCreatedAt()));
            history.insert(change(returnedLoan, DealStatus.IN_PROGRESS, returnedLoan.getCreatedAt()));
            history.insert(change(returnedLoan, DealStatus.RETURNED, returnedLoan.getCompletedAt()));
            history.insert(change(giveaway, DealStatus.IN_PROGRESS, giveaway.getCreatedAt()));
            history.insert(change(giveaway, DealStatus.COMPLETED, giveaway.getCompletedAt()));
            history.insert(change(cancelledLoan, DealStatus.IN_PROGRESS, cancelledLoan.getCreatedAt()));
            history.insert(change(cancelledLoan, DealStatus.CANCELLED, cancelledLoan.getCompletedAt()));

            notifications.insert(new Notification("alice", "Offer Accepted",
                    "Charlie accepted your offer of HK$160 for Calculus Textbook.",
                    NotificationCategory.OFFER));
            notifications.insert(new Notification("charlie", "New Offer Received",
                    "Alice offered HK$160 for your Calculus Textbook.",
                    NotificationCategory.OFFER));
            notifications.insert(new Notification("diana", "Listing Pending",
                    "Your Mini Fridge listing is awaiting admin review.",
                    NotificationCategory.LISTING));
            /* 3.6.4 The submission notice points at the listing it is about, the way the two report
             * notices above point at their reports, so the "Open" jump of the board has a target to
             * reach on a fresh database. */
            Notification submitted = new Notification("admin", "New Listing Submitted",
                    "Diana submitted '" + fridge.getTitle() + "' for review.",
                    NotificationCategory.SUBMISSION);
            submitted.setTargetType("listing");
            submitted.setTargetId(fridge.getId());
            notifications.insert(submitted);

            Review first = new Review();
            first.setSellerId(charlie.getId());
            first.setSellerUsername(charlie.getUsername());
            first.setBuyerId(bob.getId());
            first.setBuyerUsername(bob.getUsername());
            first.setListingTitle("Old Chemistry Book");
            first.setRating(5);
            first.setComment("Very smooth transaction, book in excellent condition!");
            reviews.insert(first);

            /* 4.12.2 This rating belongs to the returned loan, so the detail of 3.5.5 has one to
             * show against the trade it judges. It sits with the other seller, which keeps the
             * single rating the ratings overview of 3.8 lists for charlie. */
            Review ratedLoan = new Review();
            ratedLoan.setSellerId(diana.getId());
            ratedLoan.setSellerUsername(diana.getUsername());
            ratedLoan.setBuyerId(bob.getId());
            ratedLoan.setBuyerUsername(bob.getUsername());
            ratedLoan.setDealId(returnedLoan.getId());
            ratedLoan.setListingTitle(calculator.getTitle());
            ratedLoan.setRating(4);
            ratedLoan.setComment("Calculator worked fine; the pickup was a little late.");
            reviews.insert(ratedLoan);

            /* 4.7.3 One hidden rating next to the visible ones, so the overview of 3.8 shows both
             * states and the RESTORE branch (A3) has something to act on. It sits with diana, which
             * leaves the single visible rating of charlie exactly as it was. */
            Review hiddenRating = new Review();
            hiddenRating.setSellerId(diana.getId());
            hiddenRating.setSellerUsername(diana.getUsername());
            hiddenRating.setBuyerId(alice.getId());
            hiddenRating.setBuyerUsername(alice.getUsername());
            hiddenRating.setListingTitle("Desk Lamp");
            hiddenRating.setRating(2);
            hiddenRating.setComment("The lamp was dimmer than the photo suggested.");
            hiddenRating.setHidden(true);
            hiddenRating.setHiddenReason("Names the seller's hall and room number.");
            hiddenRating.setHiddenAt(now.minusDays(8));
            hiddenRating.setHiddenBy(admin.getUsername());
            reviews.insert(hiddenRating);

            /* 4.12.2 Three open complaints, two of them about the same listing so the queue of
             * 3.9.2 also prints "1 other open report". BR-13 allows one open report per buyer and
             * listing, which is why the two share the listing and not the buyer. */
            ListingReport chargerComplaint = report(charger, bob,
                    "The charger stopped working after two days and the seller does not answer.",
                    now.minusDays(3));
            reports.insert(chargerComplaint);
            ListingReport secondComplaint = report(charger, alice,
                    "The cable is frayed, although the listing says like new.",
                    now.minusDays(2));
            reports.insert(secondComplaint);
            reports.insert(report(lamp, eva,
                    "The lamp arrived without the LED bulb the description mentions.",
                    now.minusDays(1)));

            /* 3.6.4 The admin board carries the complaints as they arrive, with the record a click
             * opens. Without one of these the jump from the board to a report has nothing to
             * demonstrate, and the board would only ever show submissions. */
            notifications.insert(reportNotification(chargerComplaint));
            notifications.insert(reportNotification(secondComplaint));
        });
        return true;
    }

    /* 9.11.12 A listing without a picture leaves three screens empty on a fresh database: the card
     * thumbnail, the review queue card and the detail strips. The samples ship inside the jar, but
     * PhotoStore copies from a file, so the resource is spilled to a temporary file first — the
     * stored path keeps the shape read everywhere else, and nothing in the application has to learn
     * a second way of naming pictures. A sample that is missing or refused leaves the listing
     * without a photo rather than failing the whole seed. */
    private static void attachSamplePhoto(JdbcListingRepository listings, Listing listing,
                                          String sampleFile) {
        try (InputStream sample = SeedData.class.getResourceAsStream("/samples/" + sampleFile)) {
            if (sample == null) {
                return;
            }
            Path temporary = Files.createTempFile("marketplace-seed-", ".jpg");
            try {
                Files.copy(sample, temporary, StandardCopyOption.REPLACE_EXISTING);
                listing.setPhotoPaths(List.of(PhotoStore.save(temporary.toFile(), listing.getId(), 0)));
                listings.update(listing);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException | PhotoStoreException skipped) {
            System.err.println("Seed photo " + sampleFile + ": " + skipped.getMessage());
        }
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

    /* 4.12.1 The seller is read off the listing rather than passed in, so a trade can never name a
     * seller different from the one the item was posted by. */
    private static Deal deal(Listing listing, User buyer, ListingType type, DealStatus status,
                             Double offerPrice, LocalDate borrowStart, LocalDate borrowEnd,
                             LocalDateTime createdAt, LocalDateTime completedAt) {
        Deal deal = new Deal();
        deal.setListingId(listing.getId());
        deal.setListingTitle(listing.getTitle());
        deal.setBuyerId(buyer.getId());
        deal.setBuyerUsername(buyer.getUsername());
        deal.setSellerId(listing.getSellerId());
        deal.setSellerUsername(listing.getSellerUsername());
        deal.setDealType(type);
        deal.setStatus(status);
        deal.setOfferPrice(offerPrice);
        deal.setBorrowStart(borrowStart);
        deal.setBorrowEnd(borrowEnd);
        deal.setCreatedAt(createdAt);
        deal.setCompletedAt(completedAt);
        return deal;
    }

    private static DealStatusChange change(Deal deal, DealStatus status, LocalDateTime changedAt) {
        DealStatusChange change = new DealStatusChange();
        change.setDealId(deal.getId());
        change.setStatus(status);
        change.setChangedAt(changedAt);
        return change;
    }

    /* 3.6.4 The wording ReportService.report sends the administrators, so the seeded board reads
     * like one that filled itself. */
    private static Notification reportNotification(ListingReport report) {
        Notification notification = new Notification("admin", "New report",
                report.getBuyerUsername() + " reported '" + report.getListingTitle() + "'.",
                NotificationCategory.MODERATION);
        notification.setTargetType("report");
        notification.setTargetId(report.getId());
        return notification;
    }

    /* 4.12.2 The listing's facts are copied onto the report, the way ReportService.report does it:
     * the queue of 3.9 still shows what a complaint was about after the listing is removed. */
    private static ListingReport report(Listing listing, User buyer, String reason,
                                        LocalDateTime createdAt) {
        ListingReport report = new ListingReport();
        report.setListingId(listing.getId());
        report.setListingTitle(listing.getTitle());
        report.setSellerId(listing.getSellerId());
        report.setSellerUsername(listing.getSellerUsername());
        report.setBuyerId(buyer.getId());
        report.setBuyerUsername(buyer.getUsername());
        report.setReason(reason);
        report.setStatus(ListingReportStatus.OPEN);
        report.setCreatedAt(createdAt);
        return report;
    }
}
