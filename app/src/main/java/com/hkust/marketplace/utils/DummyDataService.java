package com.hkust.marketplace.utils;

import com.hkust.marketplace.models.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * In-memory data store for the frontend demo.
 * All data is lost when the application closes.
 * TODO: Replace this service with real repositories / API clients.
 */
public class DummyDataService {

    private static final DummyDataService INSTANCE = new DummyDataService();

    private final Map<String, User> users = new LinkedHashMap<>();
    private final Map<String, Listing> listings = new LinkedHashMap<>();
    private final List<Deal> deals = new ArrayList<>();
    private final List<Notification> notifications = new ArrayList<>();
    private final List<Review> reviews = new ArrayList<>();
    private final List<Offer> offers = new ArrayList<>();
    private final List<AuditEntry> auditEntries = new ArrayList<>();

    private final AtomicInteger listingIdCounter = new AtomicInteger(100);
    private final AtomicInteger dealIdCounter = new AtomicInteger(500);
    private final AtomicInteger notifIdCounter = new AtomicInteger(1);
    private final AtomicInteger reviewIdCounter = new AtomicInteger(1);
    private final AtomicInteger offerIdCounter = new AtomicInteger(1);
    private final AtomicInteger auditIdCounter = new AtomicInteger(1);

    // Predefined HKUST locations
    public static final List<String> HKUST_LOCATIONS = List.of(
            "Academic Building (LG1)",
            "Library",
            "Student Centre",
            "Hall 1 Lobby",
            "Hall 2 Lobby",
            "Hall 3 Lobby",
            "Hall 4 Lobby",
            "Hall 5 Lobby",
            "Hall 6 Lobby",
            "Hall 7 Lobby",
            "Hall 8 Lobby",
            "Hall 9 Lobby",
            "UG Hall 1",
            "UG Hall 2",
            "North Gate",
            "South Gate",
            "Shaw Auditorium",
            "Coffee Shop (LG5)",
            "Sports Hall"
    );

    public static final List<String> CATEGORIES = List.of(
            "Textbooks", "Electronics", "Furniture", "Clothing",
            "Stationery", "Sports Equipment", "Kitchenware", "Others"
    );

    public static final List<String> CONDITIONS = List.of(
            "New", "Like New", "Used", "For Parts"
    );

    private DummyDataService() {
        seedData();
    }

    public static DummyDataService getInstance() {
        return INSTANCE;
    }

    private void seedData() {
        /*
         * 3.1.8 The seeded admin is the only ADMIN account and the only way one is created: there
         * is no admin registration and admins never appear in the user list (BR-18).
         * Passwords below are plaintext on purpose - the User constructor hashes them (2.1.5).
         */
        // Admin
        User admin = new User("admin", "System Admin", "admin123", UserRole.ADMIN);
        admin.setFullName("HKUST Marketplace Admin");
        users.put("admin", admin);

        // Sample buyers
        User buyer1 = new User("alice", "Alice Chan", "password1", UserRole.BUYER);
        buyer1.setResidenceHall("Hall 3");
        users.put("alice", buyer1);

        User buyer2 = new User("bob", "Bob Wong", "password1", UserRole.BUYER);
        buyer2.setResidenceHall("Off-campus");
        users.put("bob", buyer2);

        // Sample sellers
        User seller1 = new User("charlie", "Charlie Lee", "password1", UserRole.SELLER);
        seller1.setBio("Final year CSE student selling textbooks and gadgets.");
        seller1.setPreferredMeetup("Library");
        seller1.setAverageRating(4.7);
        seller1.setRatingCount(12);
        users.put("charlie", seller1);

        User seller2 = new User("diana", "Diana Ng", "password1", UserRole.SELLER);
        seller2.setBio("Selling furniture and kitchen items before graduation.");
        seller2.setPreferredMeetup("Hall 5 Lobby");
        seller2.setAverageRating(4.3);
        seller2.setRatingCount(8);
        users.put("diana", seller2);

        // Sample listings
        Listing l1 = createListing("Calculus Textbook (Stewart)", "Barely used, 8th edition. Perfect for MATH 1013.",
                "Textbooks", ListingType.SELL, "Like New", 180.0, null, "Library", "charlie", "Charlie Lee");
        l1.setStatus(ListingStatus.LIVE);
        listings.put(l1.getId(), l1);

        Listing l2 = createListing("MacBook Pro Charger 61W", "Original Apple charger, works perfectly.",
                "Electronics", ListingType.SELL, "Used", 250.0, null, "Academic Building (LG1)", "charlie", "Charlie Lee");
        l2.setStatus(ListingStatus.LIVE);
        listings.put(l2.getId(), l2);

        Listing l3 = createListing("IKEA Desk Lamp", "Good condition, LED bulb included.",
                "Furniture", ListingType.GIVEAWAY, "Used", null, null, "Hall 5 Lobby", "diana", "Diana Ng");
        l3.setStatus(ListingStatus.LIVE);
        listings.put(l3.getId(), l3);

        Listing l4 = createListing("Graphing Calculator TI-84", "Can lend for one semester.",
                "Electronics", ListingType.LEND, "Like New", null, 90, "Student Centre", "diana", "Diana Ng");
        l4.setStatus(ListingStatus.LIVE);
        listings.put(l4.getId(), l4);

        Listing l5 = createListing("Mini Fridge", "Works well, cleaning required.",
                "Furniture", ListingType.SELL, "Used", 400.0, null, "Hall 2 Lobby", "diana", "Diana Ng");
        l5.setStatus(ListingStatus.PENDING_REVIEW);
        listings.put(l5.getId(), l5);

        // Sample deals
        Deal d1 = new Deal();
        d1.setId("D" + dealIdCounter.getAndIncrement());
        d1.setListingId(l1.getId());
        d1.setListingTitle(l1.getTitle());
        d1.setBuyerUsername("alice");
        d1.setSellerUsername("charlie");
        d1.setDealType(ListingType.SELL);
        d1.setStatus("Accepted");
        d1.setOfferPrice(160.0);
        deals.add(d1);

        // Sample notifications
        notifications.add(new Notification("alice", "Offer Accepted",
                "Charlie accepted your offer of HK$160 for Calculus Textbook.",
                NotificationCategory.OFFER));
        notifications.add(new Notification("charlie", "New Offer Received",
                "Alice offered HK$160 for your Calculus Textbook.",
                NotificationCategory.OFFER));
        notifications.add(new Notification("diana", "Listing Pending",
                "Your Mini Fridge listing is awaiting admin review.",
                NotificationCategory.LISTING));
        notifications.add(new Notification("admin", "New Listing Submitted",
                "Diana submitted 'Mini Fridge' for review.",
                NotificationCategory.SUBMISSION));

        // Sample review
        Review r1 = new Review();
        r1.setId("R" + reviewIdCounter.getAndIncrement());
        r1.setSellerUsername("charlie");
        r1.setBuyerUsername("bob");
        r1.setListingTitle("Old Chemistry Book");
        r1.setRating(5);
        r1.setComment("Very smooth transaction, book in excellent condition!");
        reviews.add(r1);
    }

    private Listing createListing(String title, String desc, String cat, ListingType type,
                                  String condition, Double price, Integer days,
                                  String meetup, String sellerUser, String sellerName) {
        Listing l = new Listing();
        l.setId("L" + listingIdCounter.getAndIncrement());
        l.setTitle(title);
        l.setDescription(desc);
        l.setCategory(cat);
        l.setType(type);
        l.setCondition(condition);
        l.setPrice(price);
        l.setLendingDays(days);
        l.setMeetupLocation(meetup);
        l.setSellerUsername(sellerUser);
        l.setSellerFullName(sellerName);
        l.setPostedAt(LocalDateTime.now().minusDays(new Random().nextInt(10)));
        return l;
    }

    // ========== User methods ==========
    public boolean usernameExists(String username) {
        return users.containsKey(username.toLowerCase());
    }

    public User findUser(String username) {
        return users.get(username.toLowerCase());
    }

    public void registerUser(User user) {
        users.put(user.getUsername().toLowerCase(), user);
    }

    /* 1.2.1 Stores an edited account: new full name and, when one was set, the new hash (BR-26). */
    public void updateUser(User user) {
        if (user == null || user.getUsername() == null) {
            return;
        }
        users.put(user.getUsername().toLowerCase(), user);
    }

    public Collection<User> getAllUsers() {
        return users.values();
    }

    public List<User> getUsersByRole(UserRole role) {
        return users.values().stream()
                .filter(u -> u.getRole() == role)
                .collect(Collectors.toList());
    }

    /* 1.2.2 Permanent removal of an account (BR-27). Listings, deals and reviews are left alone:
     * they survive the deletion and keep the username that is written on them. */
    public void removeUser(String username) {
        if (username == null) {
            return;
        }
        users.remove(username.toLowerCase());
    }

    /* 3.3.9 BR-27 / UC-A2 A7: the records that block a permanent deletion, one readable line each,
     * so the controller only prints what it is given. The order is fixed as deals, then listings,
     * then offers, so a test can assert on the list without sorting it. */
    public List<String> findUserDeletionBlockers(String username) {
        List<String> blockers = new ArrayList<>();
        if (username == null) {
            return blockers;
        }

        for (Deal deal : getDealsForUser(username)) {
            if ("InProgress".equalsIgnoreCase(deal.getStatus())) {
                blockers.add("Deal " + deal.getId() + " (" + deal.getListingTitle()
                        + ") is still in progress.");
            }
        }

        for (Listing listing : getListingsBySeller(username)) {
            ListingStatus status = listing.getStatus();
            if (status == ListingStatus.LIVE || status == ListingStatus.PENDING_REVIEW
                    || status == ListingStatus.RESERVED || status == ListingStatus.LENT) {
                blockers.add("Listing " + listing.getId() + " (" + listing.getTitle()
                        + ") is " + status.getLabel() + ".");
            }
        }

        for (Offer offer : getOffersForUser(username)) {
            OfferStatus status = offer.getStatus();
            if (status == OfferStatus.PENDING || status == OfferStatus.COUNTERED
                    || status == OfferStatus.ACCEPTED) {
                blockers.add("Offer " + offer.getId() + " on " + offer.getListingTitle()
                        + " is " + status.getLabel() + ".");
            }
        }

        return blockers;
    }

    // ========== Listing methods ==========
    public Collection<Listing> getAllListings() {
        return listings.values();
    }

    public List<Listing> getLiveListings() {
        return listings.values().stream()
                .filter(l -> l.getStatus() == ListingStatus.LIVE)
                .collect(Collectors.toList());
    }

    public List<Listing> getPendingListings() {
        return listings.values().stream()
                .filter(l -> l.getStatus() == ListingStatus.PENDING_REVIEW)
                .collect(Collectors.toList());
    }

    public List<Listing> getListingsBySeller(String username) {
        return listings.values().stream()
                .filter(l -> l.getSellerUsername().equalsIgnoreCase(username))
                .collect(Collectors.toList());
    }

    /*
     * TODO 3.3.2 目标：按状态统计某卖家的挂牌数，供用户列表的 "listings by status" 一栏使用（UC-A2 步 2）。
     * 用到的字段 / 方法：getListingsBySeller(username) 后按 Listing.getStatus() 过滤计数。
     * 分支与出口：username 为 null → 0；status 为 null → 不限状态、只数总数（单参重载走这一支）；无匹配 → 0。
     * 参数只收 ListingStatus 不收 Predicate：第 9 节换成 SQL 后，条件必须能直接落成 WHERE 子句。
     * 依赖条目：1.2.4。
     */
    public long countListingsBySeller(String username, ListingStatus status) {
        if (username == null) {
            return 0;
        }
        return getListingsBySeller(username).stream()
                .filter(l -> status == null || l.getStatus() == status)
                .count();
    }

    /* 1.2.4 Listings of a seller in any status; the total the seller dashboard shows. */
    public long countListingsBySeller(String username) {
        return countListingsBySeller(username, null);
    }

    public Listing findListing(String id) {
        return listings.get(id);
    }

    public void addListing(Listing listing) {
        if (listing.getId() == null) {
            listing.setId("L" + listingIdCounter.getAndIncrement());
        }
        listings.put(listing.getId(), listing);
    }

    public void updateListing(Listing listing) {
        listings.put(listing.getId(), listing);
    }

    public void removeListing(String id) {
        listings.remove(id);
    }

    // ========== Deal methods ==========
    public List<Deal> getDealsForBuyer(String username) {
        return deals.stream()
                .filter(d -> d.getBuyerUsername().equalsIgnoreCase(username))
                .collect(Collectors.toList());
    }

    public List<Deal> getAllDeals() {
        return new ArrayList<>(deals);
    }

    /* 1.2.4 Every deal the user took part in, on either side (UC-A2 step 6, admin user detail). */
    public List<Deal> getDealsForUser(String username) {
        if (username == null) {
            return new ArrayList<>();
        }
        return deals.stream()
                .filter(d -> username.equalsIgnoreCase(d.getBuyerUsername())
                        || username.equalsIgnoreCase(d.getSellerUsername()))
                .collect(Collectors.toList());
    }

    /*
     * TODO 3.3.2 目标：返回某用户已完成的交易条数，买卖两侧都算（UC-A2 步 2 "number of finished deals"）。
     * 用到的字段 / 方法：getDealsForUser(username) 后按 Deal.getStatus() 过滤已完成状态。
     * 状态取值：本项目的种子数据把成交后的 deal 记为 "Accepted"（seedData 里 d1），没有 "Completed"，
     * 所以这一处判定写 "Accepted"。1.1.10 把 Deal.status 改成 DealStatus 枚举后，只改这一处的比较，
     * 不要留两套字面量。
     * 分支与出口：username 为 null → getDealsForUser 返回空表 → 0；无已完成交易 → 0。
     * 依赖条目：1.2.4、1.1.10。
     */
    public long countFinishedDealsForUser(String username) {
        return getDealsForUser(username).stream()
                .filter(d -> "Accepted".equalsIgnoreCase(d.getStatus()))
                .count();
    }

    public void addDeal(Deal deal) {
        if (deal.getId() == null) {
            deal.setId("D" + dealIdCounter.getAndIncrement());
        }
        deals.add(deal);
    }

    // ========== Offer methods ==========
    public void addOffer(Offer offer) {
        if (offer.getId() == null) {
            offer.setId("O" + offerIdCounter.getAndIncrement());
        }
        offers.add(offer);
    }

    public List<Offer> getAllOffers() {
        return new ArrayList<>(offers);
    }

    /* 3.7 / BR-23 A takedown turns every open offer on the listing into Declined, so the lookup is
     * by listing rather than by user. */
    public List<Offer> getOffersForListing(String listingId) {
        if (listingId == null) {
            return new ArrayList<>();
        }
        return offers.stream()
                .filter(o -> listingId.equals(o.getListingId()))
                .collect(Collectors.toList());
    }

    /* 3.3.9 / 1.2.x Every offer the user takes part in, on either side: the buyer made it or the
     * seller received it. BR-27 blocks a deletion on both sides alike. */
    public List<Offer> getOffersForUser(String username) {
        if (username == null) {
            return new ArrayList<>();
        }
        return offers.stream()
                .filter(o -> username.equalsIgnoreCase(o.getBuyerUsername())
                        || username.equalsIgnoreCase(o.getSellerUsername()))
                .collect(Collectors.toList());
    }

    // ========== Audit methods ==========
    /* 1.2.x BR-27 step 8.4.4 A deletion leaves no row to point at, so the trail is kept here. The
     * entries are append-only; nothing in the application edits or removes one. */
    public void addAuditEntry(AuditEntry entry) {
        if (entry == null) {
            return;
        }
        if (entry.getId() == null) {
            entry.setId("AU" + auditIdCounter.getAndIncrement());
        }
        auditEntries.add(entry);
    }

    public List<AuditEntry> getAuditEntries() {
        return new ArrayList<>(auditEntries);
    }

    // ========== Notification methods ==========
    public List<Notification> getNotificationsFor(String username) {
        return notifications.stream()
                .filter(n -> n.getUsername().equalsIgnoreCase(username))
                .sorted(Comparator.comparing(Notification::getTimestamp).reversed())
                .collect(Collectors.toList());
    }

    /* 1.2.19 BR-27 also removes the notifications of a deleted account; offers and chat threads
     * would go the same way once those models exist. */
    public void removeNotificationsFor(String username) {
        if (username == null) {
            return;
        }
        notifications.removeIf(n -> username.equalsIgnoreCase(n.getUsername()));
    }

    public void addNotification(Notification n) {
        if (n.getId() == null) {
            n.setId("N" + notifIdCounter.getAndIncrement());
        }
        notifications.add(n);
    }

    // ========== Review methods ==========
    public List<Review> getReviewsForSeller(String username) {
        return reviews.stream()
                .filter(r -> r.getSellerUsername().equalsIgnoreCase(username) && !r.isHidden())
                .collect(Collectors.toList());
    }

    public List<Review> getAllReviews() {
        return new ArrayList<>(reviews);
    }

    /* 1.2.14 Reviews a seller received, hidden ones included, because the admin must see them (BR-28). */
    public List<Review> getReviewsReceivedBy(String username) {
        if (username == null) {
            return new ArrayList<>();
        }
        return reviews.stream()
                .filter(r -> username.equalsIgnoreCase(r.getSellerUsername()))
                .collect(Collectors.toList());
    }

    /* 1.2.4 Reviews a user wrote as a buyer (UC-A2 step 6, admin user detail). */
    public List<Review> getReviewsWrittenBy(String username) {
        if (username == null) {
            return new ArrayList<>();
        }
        return reviews.stream()
                .filter(r -> username.equalsIgnoreCase(r.getBuyerUsername()))
                .collect(Collectors.toList());
    }

    public void addReview(Review r) {
        if (r.getId() == null) {
            r.setId("R" + reviewIdCounter.getAndIncrement());
        }
        reviews.add(r);
    }

    // Password strength helper (demo)
    public static String checkPasswordStrength(String password) {
        if (password == null || password.isEmpty()) return "Password cannot be empty.";
        if (password.length() < 8) return "Password must be at least 8 characters.";
        boolean hasUpper = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = password.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasUpper || !hasLower || !hasDigit) {
            return "Password should contain uppercase, lowercase and a digit.";
        }
        return "OK";
    }
}
