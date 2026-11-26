package com.hkust.marketplace;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.ChatMessage;
import com.hkust.marketplace.models.ChatMessageKind;
import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.Offer;
import com.hkust.marketplace.models.OfferStatus;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.jdbc.JdbcDealRepository;
import com.hkust.marketplace.repository.jdbc.JdbcUserRepository;
import com.hkust.marketplace.services.ServiceResult;
import com.hkust.marketplace.utils.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Buyer actions of Task 1: an offer, a claim that only the first buyer keeps, a borrow that
 * returns itself, a review, and a chat that stays searchable.
 */
@DisplayName("Buyer trade - Task 1")
class BuyerTradeTest {

    private Database database;
    private AppContext context;
    private User seller;
    private User buyer;
    private User otherBuyer;

    @BeforeEach
    void openDatabase() {
        database = TestDatabase.open();
        context = AppContext.wire(database);
        JdbcUserRepository users = new JdbcUserRepository(database);
        users.insert(new User("admin", "Administrator", "Admin123", UserRole.ADMIN));
        SessionManager.login(users.findByUsername("admin").orElseThrow());
        seller = new User("charlie", "Charlie Lee", "password1", UserRole.SELLER);
        users.insert(seller);
        buyer = new User("alice", "Alice Chan", "password1", UserRole.BUYER);
        users.insert(buyer);
        otherBuyer = new User("bob", "Bob Wong", "password1", UserRole.BUYER);
        users.insert(otherBuyer);
    }

    @AfterEach
    void closeDatabase() {
        SessionManager.logout();
        context.stop();
    }

    @Test
    @DisplayName("A second claim on the same giveaway is refused and the listing stays reserved")
    void claim_onlyTheFirstBuyerSucceeds() {
        Listing listing = live("Free lamp", ListingType.GIVEAWAY);

        ServiceResult first = context.tradeService().claim(buyer.getUsername(), listing.getId());
        ServiceResult second = context.tradeService().claim(otherBuyer.getUsername(), listing.getId());

        assertTrue(first.isSuccess(), first.getMessage());
        assertFalse(second.isSuccess());
        assertEquals(ListingStatus.RESERVED, stored(listing).getStatus());
        assertEquals(1, context.dealService().forListing(listing.getId()).size());
    }

    @Test
    @DisplayName("The seller accepts one offer and the other open offer is declined")
    void accept_reservesTheListingAndDeclinesTheRest() {
        Listing listing = live("Desk lamp", ListingType.SELL);
        assertTrue(context.tradeService().submitOffer(buyer.getUsername(), listing.getId(), 40.0).isSuccess());
        assertTrue(context.tradeService().submitOffer(otherBuyer.getUsername(), listing.getId(), 50.0).isSuccess());
        Offer chosen = context.tradeService().openOffersForSeller(seller.getId()).get(0);

        ServiceResult accepted = context.tradeService().accept(seller.getUsername(), chosen.getId());

        assertTrue(accepted.isSuccess(), accepted.getMessage());
        assertEquals(ListingStatus.RESERVED, stored(listing).getStatus());
        long stillOpen = context.listingService().offersFor(listing.getId()).stream()
                .filter(offer -> offer.getStatus().isOpen()).count();
        assertEquals(0, stillOpen);
        assertEquals(1, context.dealService().forListing(listing.getId()).size());
    }

    @Test
    @DisplayName("Seller statistics count every received offer and only completed seller deals")
    void sellerStatistics_countOffersAndCompletedDeals() {
        Listing listing = live("Desk lamp", ListingType.SELL);
        assertTrue(context.tradeService().submitOffer(buyer.getUsername(), listing.getId(), 40.0).isSuccess());
        assertTrue(context.tradeService().submitOffer(otherBuyer.getUsername(), listing.getId(), 50.0).isSuccess());

        assertEquals(2, context.tradeService().offersReceivedBySeller(seller.getId()).size());
        assertEquals(0, context.tradeService().completedDealsForSeller(seller.getId()));

        Offer accepted = context.tradeService().openOffersForSeller(seller.getId()).get(0);
        assertTrue(context.tradeService().accept(seller.getUsername(), accepted.getId()).isSuccess());
        Deal deal = context.dealService().forListing(listing.getId()).get(0);
        ServiceResult completed = context.tradeService()
                .markComplete(accepted.getBuyerUsername(), deal.getId());
        assertTrue(completed.isSuccess(), completed.getMessage());

        assertEquals(2, context.tradeService().offersReceivedBySeller(seller.getId()).size());
        assertEquals(1, context.tradeService().completedDealsForSeller(seller.getId()));
        assertEquals(0, context.tradeService().completedDealsForSeller(null));
    }

    @Test
    @DisplayName("A buyer cannot accept their own pending offer, and a seller account cannot place one")
    void submitOffer_checksTheRole() {
        Listing listing = live("Chair", ListingType.SELL);
        assertTrue(context.tradeService().submitOffer(buyer.getUsername(), listing.getId(), 20.0).isSuccess());
        Offer pending = context.tradeService().offersForBuyer(buyer.getId()).get(0);

        assertFalse(context.tradeService().accept(buyer.getUsername(), pending.getId()).isSuccess());
        assertEquals(OfferStatus.PENDING, context.listingService().offersFor(listing.getId()).get(0).getStatus());
        assertFalse(context.tradeService().submitOffer(seller.getUsername(), listing.getId(), 10.0).isSuccess());
    }

    @Test
    @DisplayName("A borrow shorter than 5 seconds is refused, and an expired one is returned")
    void borrow_enforcesFiveSecondsAndReturnsItself() {
        Listing listing = live("Umbrella", ListingType.LEND);
        LocalDateTime start = LocalDateTime.now();
        assertFalse(context.tradeService().submitBorrow(buyer.getUsername(), listing.getId(),
                start, start.plusSeconds(4)).isSuccess());
        assertTrue(context.tradeService().submitBorrow(buyer.getUsername(), listing.getId(),
                start, start.plusSeconds(5)).isSuccess());
        Offer request = context.tradeService().offersForBuyer(buyer.getId()).get(0);
        assertTrue(context.tradeService().accept(seller.getUsername(), request.getId()).isSuccess());
        assertEquals(ListingStatus.LENT, stored(listing).getStatus());

        Deal deal = context.dealService().forListing(listing.getId()).get(0);
        deal.setReturnDueAt(LocalDateTime.now().minusSeconds(1));
        new JdbcDealRepository(database).update(deal);

        assertEquals(1, context.tradeService().settleExpiredBorrows());
        assertEquals(ListingStatus.LIVE, stored(listing).getStatus());
        assertEquals(DealStatus.RETURNED, context.dealService().find(deal.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Marking a claim complete lets the buyer review the seller once")
    void rateSeller_onceAfterCompletion() {
        Listing listing = live("Mug", ListingType.GIVEAWAY);
        assertTrue(context.tradeService().claim(buyer.getUsername(), listing.getId()).isSuccess());
        Deal deal = context.dealService().forListing(listing.getId()).get(0);

        assertTrue(context.tradeService().markComplete(buyer.getUsername(), deal.getId()).isSuccess());
        assertEquals(ListingStatus.GIVEN, stored(listing).getStatus());
        assertTrue(context.tradeService().rateSeller(buyer.getUsername(), deal.getId(), 4, "Careful handover.")
                .isSuccess());
        assertFalse(context.tradeService().rateSeller(buyer.getUsername(), deal.getId(), 5, "Again.").isSuccess());
        assertEquals(4.0, context.userService().find(seller.getUsername()).orElseThrow().getAverageRating());
    }

    @Test
    @DisplayName("Chat keeps every message and search returns the matching line")
    void chat_keepsHistoryAndSearchesIt() {
        Listing listing = live("Keyboard", ListingType.SELL);
        assertTrue(context.chatService().openForBuyer(buyer.getUsername(), listing.getId()).isSuccess());
        String threadId = context.chatService().threadForBuyer(buyer.getUsername(), listing.getId())
                .orElseThrow().getId();
        assertTrue(context.chatService().post(buyer.getUsername(), threadId, "Is it still available?",
                ChatMessageKind.TEXT).isSuccess());
        assertTrue(context.chatService().post(seller.getUsername(), threadId, "Yes, meet at the library.",
                ChatMessageKind.TEXT).isSuccess());
        assertFalse(context.chatService().post(otherBuyer.getUsername(), threadId, "Me too.",
                ChatMessageKind.TEXT).isSuccess());

        List<ChatMessage> found = context.chatService().search(buyer.getUsername(), threadId, "library");
        assertEquals(1, found.size());
        assertEquals(2, context.chatService().search(seller.getUsername(), threadId, "").size());
    }

    private Listing live(String title, ListingType type) {
        Listing listing = new Listing();
        listing.setTitle(title);
        listing.setDescription("Used for one semester, no damage.");
        listing.setCategory("Electronics");
        listing.setCondition("Used");
        listing.setMeetupLocation("Library");
        listing.setType(type);
        if (type == ListingType.SELL) {
            listing.setPrice(80.0);
        }
        if (type == ListingType.LEND) {
            listing.setLendingDays(7);
        }
        ServiceResult result = context.listingService().createOnBehalf(seller.getUsername(), listing, "admin");
        assertTrue(result.isSuccess(), result.getMessage());
        return listing;
    }

    private Listing stored(Listing listing) {
        return context.listingService().find(listing.getId()).orElseThrow();
    }
}
