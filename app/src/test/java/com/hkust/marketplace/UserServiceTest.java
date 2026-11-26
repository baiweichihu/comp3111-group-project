package com.hkust.marketplace;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.Notification;
import com.hkust.marketplace.models.Offer;
import com.hkust.marketplace.models.OfferStatus;
import com.hkust.marketplace.models.Review;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.jdbc.JdbcDealRepository;
import com.hkust.marketplace.repository.jdbc.JdbcListingRepository;
import com.hkust.marketplace.repository.jdbc.JdbcOfferRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReviewRepository;
import com.hkust.marketplace.repository.jdbc.JdbcUserRepository;
import com.hkust.marketplace.services.ServiceResult;
import com.hkust.marketplace.services.UserService;
import com.hkust.marketplace.utils.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// What these tests pin down (3.3.5, 3.3.6, 3.3.7, 3.3.9): the account rules the admin portal asks
// this service for, other than creation and deletion, which ServiceLayerTest already covers.
//
//   - BR-26: an edit corrects the name and, only when one was typed, the password. An empty password
//     field must leave the stored hash alone — the usual case when a name is corrected.
//   - Every refusal names the field that failed, and a refused edit writes nothing.
//   - BR-20: deactivating an account that is already inactive is refused rather than repeated, and
//     the same holds for activating one that is already active.
//   - BR-27: the blockers a deletion would report are collected in one fixed order (deals, then
//     listings, then offers), so the same account always produces the same list; a settled record
//     blocks nothing.
//   - The confirmation BR-27 requires is the typed username, and a mismatch writes nothing.
//
// Fixtures: one in-memory database per test, carrying an administrator, a seller and a buyer.
@DisplayName("UserService - editing, state changes and the deletion guards")
class UserServiceTest {

    private static final String ADMIN = "admin";
    private static final String SELLER = "charlie";
    private static final String BUYER = "alice";

    private Database database;
    private AppContext context;
    private JdbcUserRepository users;
    private JdbcListingRepository listings;
    private JdbcDealRepository deals;
    private JdbcOfferRepository offers;
    private JdbcReviewRepository reviews;

    private User seller;
    private User buyer;

    @BeforeEach
    void openDatabase() {
        database = TestDatabase.open();
        context = AppContext.wire(database);
        users = new JdbcUserRepository(database);
        listings = new JdbcListingRepository(database);
        deals = new JdbcDealRepository(database);
        offers = new JdbcOfferRepository(database);
        reviews = new JdbcReviewRepository(database);

        users.insert(new User(ADMIN, "Administrator", "Admin123", UserRole.ADMIN));
        seller = new User(SELLER, "Charlie Lee", "password1", UserRole.SELLER);
        users.insert(seller);
        buyer = new User(BUYER, "Alice Chan", "password1", UserRole.BUYER);
        users.insert(buyer);

        /* 2.2.1 Every edit below is an administrator action, so the fixture signs one in. */
        SessionManager.login(users.findByUsername(ADMIN).orElseThrow());
    }

    @AfterEach
    void closeDatabase() {
        SessionManager.logout();
        context.stop();
    }

    // --- editing an account (BR-26) ------------------------------------------------------------

    @Test
    @DisplayName("An edit with no password typed keeps the stored hash and writes the trimmed name")
    void editAccount_keepsTheStoredPasswordWhenNoneIsTyped() {
        // Input: the hash the account was created with
        String before = users.findByUsername(SELLER).orElseThrow().getPasswordHash();

        // Action
        ServiceResult result = context.userService()
                .editAccount(ADMIN, SELLER, "  Charlie C. Lee  ", null, null);

        // Expected
        assertTrue(result.isSuccess(), result.getMessage());
        User stored = users.findByUsername(SELLER).orElseThrow();
        assertEquals("Charlie C. Lee", stored.getFullName(), "the name is trimmed before it is stored");
        assertEquals(before, stored.getPasswordHash(), "an empty password field is not a new password");
        assertTrue(hasNotification(SELLER, "Account updated"), "the account is told what changed");
    }

    @Test
    @DisplayName("A refused edit names the failed field and writes nothing")
    void editAccount_refusesAnUnknownAccountAndAFailedField() {
        // Input
        UserService service = context.userService();

        // Action + Expected: the account itself
        assertTrue(service.editAccount(ADMIN, "ghost", "Ghost Name", null, null).getMessage()
                .contains("no account with the username ghost"));

        // Expected: BR-3, then BR-1, then the confirmation
        assertEquals("Full name cannot be empty.",
                service.editAccount(ADMIN, SELLER, "   ", null, null).getMessage());
        assertEquals("Password must be at least 8 characters.",
                service.editAccount(ADMIN, SELLER, "Charlie Lee", "Pass1", "Pass1").getMessage());
        assertEquals("Passwords do not match.",
                service.editAccount(ADMIN, SELLER, "Charlie Lee", "Password1", "Password2").getMessage());

        // Expected: nothing from the four attempts reached the row
        assertEquals("Charlie Lee", users.findByUsername(SELLER).orElseThrow().getFullName());
    }

    @Test
    @DisplayName("A new password is hashed, and it is the one the account signs in with afterwards")
    void editAccount_storesANewPasswordThatSignsIn() {
        // Action
        ServiceResult result = context.userService()
                .editAccount(ADMIN, SELLER, "Charlie Lee", "NewPassw0rd", "NewPassw0rd");

        // Expected: BR-4, no raw password reaches the row
        assertTrue(result.isSuccess(), result.getMessage());
        assertTrue(context.authService().authenticate(SELLER, "NewPassw0rd", UserRole.SELLER).isSuccess());
        assertFalse(context.authService().authenticate(SELLER, "password1", UserRole.SELLER).isSuccess(),
                "the password it replaced stops working");
    }

    @Test
    @DisplayName("A buyer updates their own profile without an administrator session")
    void updateOwnProfile_letsTheSignedInBuyerEditTheirOwnAccount() {
        SessionManager.login(users.findByUsername(BUYER).orElseThrow());

        ServiceResult result = context.userService()
                .updateOwnProfile(BUYER, null, "Alice Wong", null, null);

        assertTrue(result.isSuccess(), result.getMessage());
        assertEquals("Alice Wong", users.findByUsername(BUYER).orElseThrow().getFullName());
    }

    /* 3.4.3 / 3.4.8 The name is corrected through the same rule as any other edit; nothing else
     * moves, and the account is told (BR-3, BR-26). */
    @Test
    @DisplayName("The administrator edits their own profile through the same rule")
    void updateOwnProfile_editsTheAdministratorsOwnAccount() {
        // Action
        ServiceResult result = context.userService()
                .updateOwnProfile(ADMIN, null, "Head Admin", null, null);

        // Expected: UC-C1 step 3.2, one rule seen from the other side
        assertTrue(result.isSuccess(), result.getMessage());
        assertEquals("Head Admin", users.findByUsername(ADMIN).orElseThrow().getFullName());
        assertTrue(hasNotification(ADMIN, "Account updated"));
    }

    @Test
    @DisplayName("A seller updates their profile and changes password with the current one")
    void updateSellerProfile_savesSellerFieldsAndHashesTheNewPassword() {
        SessionManager.login(users.findByUsername(SELLER).orElseThrow());

        ServiceResult result = context.userService().updateSellerProfile(SELLER, "password1",
                "Charlie C. Lee", "NewPassw0rd", "NewPassw0rd", "Available for pickup.",
                "Library");

        assertTrue(result.isSuccess(), result.getMessage());
        User updated = users.findByUsername(SELLER).orElseThrow();
        assertEquals("Charlie C. Lee", updated.getFullName());
        assertEquals("Available for pickup.", updated.getBio());
        assertEquals("Library", updated.getPreferredMeetup());
        assertTrue(context.authService().authenticate(SELLER, "NewPassw0rd", UserRole.SELLER).isSuccess());
        assertFalse(context.authService().authenticate(SELLER, "password1", UserRole.SELLER).isSuccess());
        assertEquals("Charlie C. Lee", SessionManager.getCurrentUser().getFullName());
    }

    @Test
    @DisplayName("A seller can save multiple preferred meet-up locations")
    void updateSellerProfile_savesMultipleMeetupLocations() {
        SessionManager.login(users.findByUsername(SELLER).orElseThrow());

        ServiceResult result = context.userService().updateSellerProfileWithMeetups(SELLER, null,
                "Charlie Lee", null, null, "Available for pickup.",
                List.of("Library", "Student Centre"));

        assertTrue(result.isSuccess(), result.getMessage());
        User updated = users.findByUsername(SELLER).orElseThrow();
        assertEquals(List.of("Library", "Student Centre"), updated.getPreferredMeetupLocations());
        assertEquals("Library|Student Centre", updated.getPreferredMeetup());
    }

    @Test
    @DisplayName("A seller cannot save a preferred meet-up location outside the offered choices")
    void updateSellerProfile_refusesInvalidMeetupInSelection() {
        SessionManager.login(users.findByUsername(SELLER).orElseThrow());

        ServiceResult result = context.userService().updateSellerProfileWithMeetups(SELLER, null,
                "Changed Name", null, null, "Available for pickup.",
                List.of("Library", "Not on campus"));

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("valid preferred meet-up locations"));
        assertEquals("Charlie Lee", users.findByUsername(SELLER).orElseThrow().getFullName());
    }

    @Test
    @DisplayName("An overlong seller bio is refused without changing stored fields")
    void updateSellerProfile_refusesOverlongBio() {
        SessionManager.login(users.findByUsername(SELLER).orElseThrow());
        String originalBio = seller.getBio();
        String originalMeetup = seller.getPreferredMeetup();

        ServiceResult result = context.userService().updateSellerProfile(SELLER, null,
                "Charlie Lee", null, null, "x".repeat(501), "Library");

        assertFalse(result.isSuccess());
        assertTrue(result.getMessages().get(0).contains("500 characters"));
        User unchanged = users.findByUsername(SELLER).orElseThrow();
        assertEquals("Charlie Lee", unchanged.getFullName());
        assertEquals(originalBio, unchanged.getBio());
        assertEquals(originalMeetup, unchanged.getPreferredMeetup());
    }

    @Test
    @DisplayName("A seller cannot save a meet-up location outside the offered choices")
    void updateSellerProfile_refusesInvalidMeetup() {
        SessionManager.login(users.findByUsername(SELLER).orElseThrow());

        ServiceResult result = context.userService().updateSellerProfile(SELLER, null,
                "Charlie Lee", null, null, "Available for pickup.", "Not on campus");

        assertFalse(result.isSuccess());
        assertTrue(result.getMessages().get(0).contains("valid preferred meet-up"));
        assertEquals("Charlie Lee", users.findByUsername(SELLER).orElseThrow().getFullName());
    }

    @Test
    @DisplayName("A seller's password change is refused when the current password is wrong")
    void updateSellerProfile_refusesWrongCurrentPassword() {
        SessionManager.login(users.findByUsername(SELLER).orElseThrow());

        ServiceResult result = context.userService().updateSellerProfile(SELLER, "wrong",
                "Charlie Lee", "NewPassw0rd", "NewPassw0rd", null, null);

        assertFalse(result.isSuccess());
        assertTrue(result.getMessages().get(0).contains("current password is not correct"));
        assertTrue(context.authService().authenticate(SELLER, "password1", UserRole.SELLER).isSuccess());
    }

    /* 3.4.3 BR-16: an administrator's own password change is confirmed with the current password,
     * the one place BR-16 applies to an administrator. */
    @Test
    @DisplayName("A password change on the administrator's own account needs the current password")
    void updateOwnProfile_changesThePasswordWithTheCurrentOne() {
        // Action: the fixture's ADMIN password is Admin123
        ServiceResult result = context.userService()
                .updateOwnProfile(ADMIN, "Admin123", "Administrator", "NewPassw0rd", "NewPassw0rd");

        // Expected: BR-4, the new password signs in and the old one stops working
        assertTrue(result.isSuccess(), result.getMessage());
        assertTrue(context.authService().authenticate(ADMIN, "NewPassw0rd", UserRole.ADMIN).isSuccess());
        assertFalse(context.authService().authenticate(ADMIN, "Admin123", UserRole.ADMIN).isSuccess());
    }

    /* 3.4.4 A3: a wrong current password is refused and the stored hash is left alone. */
    @Test
    @DisplayName("A wrong current password is refused and writes nothing")
    void updateOwnProfile_refusesAWrongCurrentPassword() {
        // Input
        String before = users.findByUsername(ADMIN).orElseThrow().getPasswordHash();

        // Action
        ServiceResult result = context.userService()
                .updateOwnProfile(ADMIN, "wrong123", "Administrator", "NewPassw0rd", "NewPassw0rd");

        // Expected
        assertEquals("The current password is not correct.", result.getMessage());
        assertEquals(before, users.findByUsername(ADMIN).orElseThrow().getPasswordHash());
    }

    /* 3.4.7 A7: a save that changes nothing is refused, and no notification is sent. */
    @Test
    @DisplayName("A save that changes nothing is refused")
    void updateOwnProfile_refusesAProfileThatDidNotChange() {
        // Action
        ServiceResult result = context.userService()
                .updateOwnProfile(ADMIN, null, "Administrator", null, null);

        // Expected
        assertEquals("There is nothing to update.", result.getMessage());
        assertFalse(hasNotification(ADMIN, "Account updated"),
                "nothing changed, so nothing is announced");
    }

    /* 3.4.7 A7: re-typing the stored password as the new one leaves everything as it is, so it is
     * refused like an untouched form instead of being written back as a fresh hash. */
    @Test
    @DisplayName("Re-typing the current password as the new one is refused as no change")
    void updateOwnProfile_refusesANewPasswordThatRepeatsTheCurrentOne() {
        // Input
        String before = users.findByUsername(ADMIN).orElseThrow().getPasswordHash();

        // Action: the current password is right, and the new password repeats it twice
        ServiceResult result = context.userService()
                .updateOwnProfile(ADMIN, "Admin123", "Administrator", "Admin123", "Admin123");

        // Expected: the same sentence as an untouched form, and nothing written or announced
        assertEquals("There is nothing to update.", result.getMessage());
        assertEquals(before, users.findByUsername(ADMIN).orElseThrow().getPasswordHash(),
                "the stored hash is left as it was");
        assertFalse(hasNotification(ADMIN, "Account updated"),
                "nothing changed, so nothing is announced");
        assertTrue(context.authService().authenticate(ADMIN, "Admin123", UserRole.ADMIN).isSuccess());
    }

    // --- deactivate and activate (BR-20, BR-25) ------------------------------------------------

    @Test
    @DisplayName("Deactivating twice is refused, and so is activating an active account")
    void deactivateAndActivate_refuseAStateThatIsAlreadySet() {
        // Input
        UserService service = context.userService();

        // Action + Expected: the first deactivation applies
        assertTrue(service.deactivate(SELLER).isSuccess());
        assertFalse(users.findByUsername(SELLER).orElseThrow().isActive());

        // Expected: 3.6.8, the account itself is told rather than the administrator who acted
        assertTrue(context.notificationService().forUser(SELLER).stream()
                        .anyMatch(n -> "Account deactivated".equals(n.getTitle())),
                "the deactivated account must be told");

        // Expected: BR-20, the second one says what the state already is
        assertEquals(SELLER + " is already deactivated.", service.deactivate(SELLER).getMessage());

        // Action + Expected: and the same on the way back
        assertTrue(service.activate(SELLER).isSuccess());
        assertTrue(users.findByUsername(SELLER).orElseThrow().isActive());
        assertTrue(context.notificationService().forUser(SELLER).stream()
                        .anyMatch(n -> "Account activated".equals(n.getTitle())),
                "the activated account must be told");
        assertEquals(SELLER + " is already active.", service.activate(SELLER).getMessage());
    }

    @Test
    @DisplayName("An unknown account cannot be deactivated, activated or edited")
    void stateChanges_refuseAnUnknownAccount() {
        // Input
        UserService service = context.userService();

        // Action + Expected
        assertTrue(service.deactivate("ghost").getMessage().contains("no account"));
        assertTrue(service.activate("ghost").getMessage().contains("no account"));
        assertTrue(service.deactivate(null).getMessage().contains("no account"),
                "a blank name is answered without a query");
    }

    // --- the deletion guards (BR-27) -----------------------------------------------------------

    @Test
    @DisplayName("The blockers come back as deal, then listing, then offer, in that order")
    void deletionBlockers_keepAFixedOrder() {
        // Input: one record of each kind, all three of them still in circulation
        runningDeal();
        ownListing(ListingStatus.LIVE);
        openOffer();

        // Action
        List<String> blockers = context.userService().deletionBlockers(SELLER);

        // Expected: 3.3.9, the order is what a test and a dialog can both rely on
        assertEquals(3, blockers.size(), blockers.toString());
        assertTrue(blockers.get(0).contains("Deal"), blockers.get(0));
        assertTrue(blockers.get(1).contains("Listing"), blockers.get(1));
        assertTrue(blockers.get(2).contains("Offer"), blockers.get(2));
    }

    @Test
    @DisplayName("A settled deal, a sold listing and a declined offer block nothing")
    void deletionBlockers_ignoreSettledRecords() {
        // Input
        deal(DealStatus.COMPLETED);
        ownListing(ListingStatus.SOLD);
        offer(OfferStatus.DECLINED);

        // Action + Expected: BR-27 removes the account and keeps the history these records form
        assertTrue(context.userService().deletionBlockers(SELLER).isEmpty());
        assertTrue(context.userService().deletionBlockers("ghost").isEmpty(), "an unknown account blocks nothing");
        assertTrue(context.userService().deletionBlockers(null).isEmpty());
    }

    @Test
    @DisplayName("A deletion needs the username typed exactly, and a mismatch writes nothing")
    void deleteAccount_requiresTheTypedUsernameToMatch() {
        // Action: a name that is close but not the one stored
        ServiceResult result = context.userService().deleteAccount(ADMIN, SELLER, "Charlie");

        // Expected
        assertFalse(result.isSuccess());
        assertEquals("Type the username exactly to confirm the deletion.", result.getMessage());
        assertTrue(users.findByUsername(SELLER).isPresent(), "the account is untouched");

        // Action: the exact name goes through
        assertTrue(context.userService().deleteAccount(ADMIN, SELLER, SELLER).isSuccess());
        assertTrue(users.findByUsername(SELLER).isEmpty());
    }

    // --- fixtures ------------------------------------------------------------------------------

    private Listing ownListing(ListingStatus status) {
        Listing listing = new Listing();
        listing.setTitle("Calculus Textbook");
        listing.setDescription("Used for one semester, no damage.");
        listing.setCategory("Textbooks");
        listing.setCondition("Used");
        listing.setMeetupLocation("Library");
        listing.setType(ListingType.SELL);
        listing.setPrice(180.0);
        listing.setStatus(status);
        listing.setSellerId(seller.getId());
        listing.setSellerUsername(seller.getUsername());
        listing.setSellerFullName(seller.getFullName());
        listings.insert(listing);
        return listing;
    }

    private Deal runningDeal() {
        return deal(DealStatus.IN_PROGRESS);
    }

    private Deal deal(DealStatus status) {
        Deal deal = new Deal();
        deal.setListingId("L101");
        deal.setListingTitle("Desk Lamp");
        deal.setBuyerId(buyer.getId());
        deal.setBuyerUsername(buyer.getUsername());
        deal.setSellerId(seller.getId());
        deal.setSellerUsername(seller.getUsername());
        deal.setDealType(ListingType.SELL);
        deal.setStatus(status);
        deals.insert(deal);
        return deal;
    }

    private Offer openOffer() {
        return offer(OfferStatus.PENDING);
    }

    // --- what the Manage Users screen lists (3.3.3) ----------------------------------------------

    @Test
    @DisplayName("The list hides administrators and ANDs the three filters")
    void visibleUsers_hidesAdministratorsAndAppliesEveryFilter() {
        // Input: a second seller who can no longer sign in, so role and state have something to
        // tell apart
        User retired = new User("diana", "Diana Wong", "password1", UserRole.SELLER);
        retired.setActive(false);
        users.insert(retired);

        UserService service = context.userService();

        // Expected: BR-18 keeps the administrator out whatever the filters say
        assertTrue(service.visibleUsers(UserService.ANY_ROLE, UserService.ANY_STATE, null).stream()
                        .noneMatch(u -> u.getRole() == UserRole.ADMIN),
                "no administrator may appear in the list");

        // Expected: each filter narrows, and two of them together narrow further
        assertEquals(2, service.visibleUsers(UserRole.SELLER.getLabel(),
                UserService.ANY_STATE, null).size());
        assertEquals(1, service.visibleUsers(UserRole.SELLER.getLabel(),
                UserService.ACTIVE_STATE, null).size());
        assertEquals("diana", service.visibleUsers(UserService.ANY_ROLE,
                UserService.DEACTIVATED_STATE, null).get(0).getUsername());

        // Expected: the keyword is matched against the username and the full name, ignoring case
        assertEquals(1, service.visibleUsers(UserService.ANY_ROLE, UserService.ANY_STATE, "ALICE")
                .size(), "the username matches, and so does the same account's full name");
        assertEquals(1, service.visibleUsers(UserService.ANY_ROLE, UserService.ANY_STATE, "lee")
                .size(), "the full name matches too");
        assertEquals(0, service.visibleUsers(UserService.ANY_ROLE, UserService.ANY_STATE, "nobody")
                .size());
    }

    @Test
    @DisplayName("The newest account is listed first, and an unset filter is not a filter")
    void visibleUsers_listsNewestFirstAndTellsAFilteredListFromAnUnfilteredOne() {
        // Input: an account created later than the fixture's three
        User late = new User("eve", "Eve Lam", "password1", UserRole.BUYER);
        late.setCreatedAt(LocalDateTime.now().plusMinutes(5));
        users.insert(late);

        UserService service = context.userService();

        // Expected: UC-A2 step 2
        assertEquals("eve", service.visibleUsers(UserService.ANY_ROLE, UserService.ANY_STATE, null)
                .get(0).getUsername());

        // Expected: 3.3.3 A1 and A2 are told apart by whether anything is actually set
        assertFalse(service.filtersAccounts(UserService.ANY_ROLE, UserService.ANY_STATE, "  "));
        assertTrue(service.filtersAccounts(UserService.ANY_ROLE, UserService.ANY_STATE, "alice"));
        assertTrue(service.filtersAccounts(UserRole.BUYER.getLabel(), UserService.ANY_STATE, null));
        assertTrue(service.filtersAccounts(UserService.ANY_ROLE, UserService.ACTIVE_STATE, null));
    }

    @Test
    @DisplayName("A blocked deletion carries the blockers and the way out in one paragraph")
    void deletionRefusal_namesTheBlockerAndTheAlternative() {
        UserService service = context.userService();

        // Expected: nothing blocks an account with no open record
        assertTrue(service.deletionRefusal(BUYER).isEmpty(), "an unblocked deletion says nothing");

        // Input: an open offer blocks the buyer
        offer(OfferStatus.PENDING);

        // Expected: the paragraph repeats the blocker and points at the action that is available
        String refusal = service.deletionRefusal(BUYER).orElseThrow();
        assertTrue(refusal.contains("Offer"), refusal);
        assertTrue(refusal.contains("Deactivate the account instead"), refusal);
    }

    // --- what a state change must leave alone (BR-25, BR-27) ------------------------------------

    @Test
    @DisplayName("An edit cannot rename the account or change its role")
    void editAccount_leavesTheUsernameAndTheRoleAsTheyWere() {
        // Action: everything the profile form can send
        ServiceResult result = context.userService()
                .editAccount(ADMIN, SELLER, "Charlie C. Lee", "Password1", "Password1");

        // Expected: neither is a field of the edit, so both survive a successful write
        assertTrue(result.isSuccess(), result.getMessage());
        User stored = users.findByUsername(SELLER).orElseThrow();
        assertEquals(SELLER, stored.getUsername());
        assertEquals(UserRole.SELLER, stored.getRole());
        assertTrue(users.findByUsername("Charlie C. Lee").isEmpty(), "a full name is not a login");
    }

    @Test
    @DisplayName("Deactivating and activating changes who may sign in and nothing else (BR-25)")
    void deactivateAndActivate_leaveTheTradingRecordsAlone() {
        // Input: one record of each kind, all of them still in circulation
        Listing listing = ownListing(ListingStatus.LIVE);
        Deal deal = runningDeal();
        Offer offer = openOffer();
        receivedReview(4);

        // Action
        assertTrue(context.userService().deactivate(SELLER).isSuccess());

        // Expected: BR-25, the account stops signing in while its records stay where they were
        assertFalse(context.authService().authenticate(SELLER, "password1", UserRole.SELLER)
                .isSuccess());
        assertEquals(ListingStatus.LIVE,
                listings.findById(listing.getId()).orElseThrow().getStatus());
        assertEquals(DealStatus.IN_PROGRESS, deals.findById(deal.getId()).orElseThrow().getStatus());
        assertEquals(OfferStatus.PENDING, offers.findById(offer.getId()).orElseThrow().getStatus());
        assertEquals(1, reviews.getReviewsReceivedBySellerId(seller.getId()).size(),
                "the rating it received stays");

        // Action
        assertTrue(context.userService().activate(SELLER).isSuccess());

        // Expected: and the same holds on the way back
        assertTrue(users.findByUsername(SELLER).orElseThrow().isActive());
        assertEquals(ListingStatus.LIVE,
                listings.findById(listing.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("A running deal blocks the deletion of both of its parties")
    void deletionBlockers_nameARunningDealOnEitherSide() {
        // Input: one running deal, the only record in the database
        runningDeal();

        // Action
        List<String> sellerBlockers = context.userService().deletionBlockers(SELLER);
        List<String> buyerBlockers = context.userService().deletionBlockers(BUYER);

        // Expected: 3.3.9 A7, a deal holds both sides, and the sentence says which state it is in
        assertEquals(1, sellerBlockers.size(), sellerBlockers.toString());
        assertTrue(sellerBlockers.get(0).contains("Deal"), sellerBlockers.get(0));
        assertTrue(sellerBlockers.get(0).contains("in progress"), sellerBlockers.get(0));
        assertEquals(1, buyerBlockers.size(), buyerBlockers.toString());
        assertTrue(buyerBlockers.get(0).contains("Deal"), buyerBlockers.get(0));

        // Expected: and the deletion is refused rather than half done
        assertFalse(context.userService().deleteAccount(ADMIN, BUYER, BUYER).isSuccess());
        assertTrue(users.findByUsername(BUYER).isPresent(), "the account is untouched");
    }

    @Test
    @DisplayName("An offer still waiting blocks the deletion of both of its parties")
    void deletionBlockers_nameAnOpenOfferOnEitherSide() {
        // Input: one offer still waiting on an answer
        offer(OfferStatus.PENDING);

        // Action
        List<String> sellerBlockers = context.userService().deletionBlockers(SELLER);
        List<String> buyerBlockers = context.userService().deletionBlockers(BUYER);

        // Expected: 3.3.9 A7, the offer holds both sides and is named with the listing it is on
        assertEquals(1, sellerBlockers.size(), sellerBlockers.toString());
        assertTrue(sellerBlockers.get(0).contains("Offer"), sellerBlockers.get(0));
        assertTrue(sellerBlockers.get(0).contains("Desk Lamp"), sellerBlockers.get(0));
        assertEquals(1, buyerBlockers.size(), buyerBlockers.toString());
        assertTrue(buyerBlockers.get(0).contains("Offer"), buyerBlockers.get(0));

        // Expected: and neither account can be deleted while it waits
        assertFalse(context.userService().deleteAccount(ADMIN, BUYER, BUYER).isSuccess());
        assertFalse(context.userService().deleteAccount(ADMIN, SELLER, SELLER).isSuccess());
        assertTrue(users.findByUsername(BUYER).isPresent(), "the account is untouched");
        assertTrue(users.findByUsername(SELLER).isPresent(), "the account is untouched");

        // Input: a second offer that was countered, which awaits an answer as well
        offer(OfferStatus.COUNTERED);

        // Expected: it blocks on its own account, so both open states hold the deletion
        assertEquals(2, context.userService().deletionBlockers(SELLER).size());
    }

    @Test
    @DisplayName("A deletion keeps the trading record and frees the username for a new account (BR-27)")
    void deleteAccount_keepsTheHistoryAndFreesTheUsername() {
        // Input: a settled record of each kind, and a second administrator to be told
        users.insert(new User("admin2", "Second Administrator", "Password1", UserRole.ADMIN));
        Listing settledListing = ownListing(ListingStatus.SOLD);
        Deal settledDeal = deal(DealStatus.COMPLETED);
        receivedReview(5);
        String removedId = seller.getId();

        // Action
        ServiceResult result = context.userService().deleteAccount(ADMIN, SELLER, SELLER);

        // Expected: BR-27, the account goes and the record it took part in stays
        assertTrue(result.isSuccess(), result.getMessage());
        assertTrue(users.findByUsername(SELLER).isEmpty());
        assertEquals(SELLER,
                listings.findById(settledListing.getId()).orElseThrow().getSellerUsername());
        assertEquals(DealStatus.COMPLETED,
                deals.findById(settledDeal.getId()).orElseThrow().getStatus());
        assertEquals(SELLER,
                reviews.getReviewsReceivedBySellerId(removedId).get(0).getSellerUsername());

        // Expected: the other administrator is told, the one who pressed the button is not
        assertTrue(hasNotification("admin2", "Account deleted"));
        assertFalse(hasNotification(ADMIN, "Account deleted"));

        // Action: the username is free again
        ServiceResult registered = context.userService()
                .register(SELLER, "Charlie Lee", "Password1", "Password1", UserRole.SELLER);

        // Expected: 9.3.12, the new account carries a new id, so the old record is not inherited
        assertTrue(registered.isSuccess(), registered.getMessage());
        User reborn = users.findByUsername(SELLER).orElseThrow();
        assertNotEquals(removedId, reborn.getId());
        assertTrue(listings.getListingsBySellerId(reborn.getId()).isEmpty());
        assertTrue(deals.getDealsForUserId(reborn.getId()).isEmpty());
        assertTrue(reviews.getReviewsWrittenByBuyerId(reborn.getId()).isEmpty());
    }

    // --- fixtures ------------------------------------------------------------------------------

    private Review receivedReview(int rating) {
        Review review = new Review();
        review.setSellerId(seller.getId());
        review.setSellerUsername(seller.getUsername());
        review.setBuyerId(buyer.getId());
        review.setBuyerUsername(buyer.getUsername());
        review.setListingTitle("Desk Lamp");
        review.setRating(rating);
        review.setComment("As described.");
        reviews.insert(review);
        return review;
    }

    private Offer offer(OfferStatus status) {
        Offer offer = new Offer();
        offer.setListingId("L101");
        offer.setListingTitle("Desk Lamp");
        offer.setBuyerId(buyer.getId());
        offer.setBuyerUsername(buyer.getUsername());
        offer.setSellerId(seller.getId());
        offer.setSellerUsername(seller.getUsername());
        offer.setKind(ListingType.SELL);
        offer.setPrice(100.0);
        offer.setStatus(status);
        offers.insert(offer);
        return offer;
    }

    private boolean hasNotification(String username, String title) {
        List<Notification> board = context.notificationService().forUser(username);
        return board.stream().anyMatch(n -> title.equals(n.getTitle()));
    }
}
