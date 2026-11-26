package com.hkust.marketplace.services;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.DealStatusChange;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.models.Offer;
import com.hkust.marketplace.models.OfferStatus;
import com.hkust.marketplace.models.Review;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.DealRepository;
import com.hkust.marketplace.repository.DealStatusHistoryRepository;
import com.hkust.marketplace.repository.ListingRepository;
import com.hkust.marketplace.repository.OfferRepository;
import com.hkust.marketplace.repository.ReviewRepository;
import com.hkust.marketplace.repository.UserRepository;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Buyer actions on a listing, and the seller replies those actions wait on.
 *
 * <p>A sale or a borrow stays a request until the seller accepts it. A giveaway is taken by the
 * first claim: the listing moves only while it is still live, so a second claim finds nothing to
 * take. Role checks live here, not only on the screen.
 */
public final class TradeService {

    /** Shortest borrow the brief allows, so a return can be tried without waiting a day. */
    public static final Duration MINIMUM_BORROW = Duration.ofSeconds(5);

    private static final int MAX_REVIEW_LENGTH = 500;

    private final Database database;
    private final UserRepository users;
    private final ListingRepository listings;
    private final OfferRepository offers;
    private final DealRepository deals;
    private final DealStatusHistoryRepository history;
    private final ReviewRepository reviews;
    private final ReviewService reviewService;
    private final NotificationService notifications;

    public TradeService(Database database, UserRepository users, ListingRepository listings,
                        OfferRepository offers, DealRepository deals,
                        DealStatusHistoryRepository history, ReviewRepository reviews,
                        ReviewService reviewService, NotificationService notifications) {
        this.database = database;
        this.users = users;
        this.listings = listings;
        this.offers = offers;
        this.deals = deals;
        this.history = history;
        this.reviews = reviews;
        this.reviewService = reviewService;
        this.notifications = notifications;
    }

    /**
     * Submits a price offer on a live sale.
     */
    public ServiceResult submitOffer(String buyerUsername, String listingId, Double price) {
        Optional<User> buyer = requireBuyer(buyerUsername);
        if (buyer.isEmpty()) {
            return buyerRefusal(buyerUsername);
        }
        if (price == null || price <= 0 || price.isNaN() || price.isInfinite()) {
            return ServiceResult.refused("Enter a price greater than zero.");
        }
        Optional<Listing> listing = requireLive(listingId, ListingType.SELL);
        if (listing.isEmpty()) {
            return liveRefusal(listingId, ListingType.SELL);
        }
        if (sameAccount(buyer.get(), listing.get())) {
            return ServiceResult.refused("You cannot make an offer on your own listing.");
        }
        ServiceResult duplicate = openRequest(buyer.get(), listing.get());
        if (duplicate != null) {
            return duplicate;
        }

        Offer offer = baseOffer(buyer.get(), listing.get());
        offer.setPrice(price);
        offers.insert(offer);
        notifications.send(listing.get().getSellerUsername(), "New offer",
                "@" + buyer.get().getUsername() + " offered HK$" + price
                        + " for '" + listing.get().getTitle() + "'.",
                NotificationCategory.OFFER, "listing", listing.get().getId());
        return ServiceResult.ok();
    }

    /**
     * Submits a borrow request. The window must last at least {@link #MINIMUM_BORROW}.
     */
    public ServiceResult submitBorrow(String buyerUsername, String listingId,
                                      LocalDateTime start, LocalDateTime end) {
        Optional<User> buyer = requireBuyer(buyerUsername);
        if (buyer.isEmpty()) {
            return buyerRefusal(buyerUsername);
        }
        if (start == null || end == null || Duration.between(start, end).compareTo(MINIMUM_BORROW) < 0) {
            return ServiceResult.refused("The borrow must last at least 5 seconds.");
        }
        Optional<Listing> listing = requireLive(listingId, ListingType.LEND);
        if (listing.isEmpty()) {
            return liveRefusal(listingId, ListingType.LEND);
        }
        if (sameAccount(buyer.get(), listing.get())) {
            return ServiceResult.refused("You cannot request your own listing.");
        }
        ServiceResult duplicate = openRequest(buyer.get(), listing.get());
        if (duplicate != null) {
            return duplicate;
        }

        Offer offer = baseOffer(buyer.get(), listing.get());
        offer.setBeganBorrowDate(start.toLocalDate());
        offer.setBorrowStartAt(start);
        offer.setBorrowEndAt(end);
        offers.insert(offer);
        notifications.send(listing.get().getSellerUsername(), "Borrow request",
                "@" + buyer.get().getUsername() + " asked to borrow '"
                        + listing.get().getTitle() + "' until " + end + ".",
                NotificationCategory.OFFER, "listing", listing.get().getId());
        return ServiceResult.ok();
    }

    /**
     * Claims a live giveaway. Only the first claim succeeds.
     */
    public ServiceResult claim(String buyerUsername, String listingId) {
        Optional<User> buyer = requireBuyer(buyerUsername);
        if (buyer.isEmpty()) {
            return buyerRefusal(buyerUsername);
        }
        Optional<Listing> found = listings.findById(listingId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no listing with the id " + listingId + ".");
        }
        Listing listing = found.get();
        if (listing.getType() != ListingType.GIVEAWAY) {
            return ServiceResult.refused("Only a giveaway can be claimed.");
        }
        if (listing.getStatus() != ListingStatus.LIVE) {
            return ServiceResult.refused("This listing is no longer available.");
        }
        if (sameAccount(buyer.get(), listing)) {
            return ServiceResult.refused("You cannot claim your own listing.");
        }

        ServiceResult[] outcome = new ServiceResult[1];
        database.inTransaction(connection -> {
            if (!listings.changeStatusIf(listing.getId(), ListingStatus.LIVE, ListingStatus.RESERVED)) {
                outcome[0] = ServiceResult.refused("This listing is no longer available.");
                return;
            }
            Offer offer = baseOffer(buyer.get(), listing);
            offer.setStatus(OfferStatus.ACCEPTED);
            offers.insert(offer);
            Deal deal = openDeal(offer, null, null);
            deals.insert(deal);
            history.insert(opening(deal, buyer.get().getUsername()));
            declineOthers(listing.getId(), offer.getId());
            outcome[0] = ServiceResult.ok();
        });
        if (outcome[0] != null && outcome[0].isSuccess()) {
            notifications.send(listing.getSellerUsername(), "Item claimed",
                    "@" + buyer.get().getUsername() + " claimed '" + listing.getTitle() + "'.",
                    NotificationCategory.OFFER, "listing", listing.getId());
        }
        return outcome[0] == null
                ? ServiceResult.refused("This listing is no longer available.")
                : outcome[0];
    }

    /**
     * Withdraws the buyer's own open request.
     */
    public ServiceResult withdraw(String buyerUsername, String offerId) {
        Optional<User> buyer = requireBuyer(buyerUsername);
        if (buyer.isEmpty()) {
            return buyerRefusal(buyerUsername);
        }
        Optional<Offer> found = offers.findById(offerId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no request with the id " + offerId + ".");
        }
        Offer offer = found.get();
        if (!buyer.get().getId().equals(offer.getBuyerId())) {
            return ServiceResult.refused("This request belongs to another account.");
        }
        if (!offer.getStatus().isOpen()) {
            return ServiceResult.refused("This request is already " + offer.getStatus().getLabel() + ".");
        }
        offer.setStatus(OfferStatus.WITHDRAWN);
        offers.update(offer);
        notifications.send(offer.getSellerUsername(), "Request withdrawn",
                "@" + buyer.get().getUsername() + " withdrew the request on '"
                        + offer.getListingTitle() + "'.",
                NotificationCategory.OFFER, "listing", offer.getListingId());
        return ServiceResult.ok();
    }

    /**
     * Accepts a pending request as the seller, or a counter as the buyer.
     */
    public ServiceResult accept(String actorUsername, String offerId) {
        Optional<Offer> found = offers.findById(offerId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no request with the id " + offerId + ".");
        }
        Offer offer = found.get();
        Optional<User> actor = users.findByUsername(actorUsername);
        if (actor.isEmpty() || !actor.get().isActive()) {
            return ServiceResult.refused("Sign in to do this.");
        }
        User user = actor.get();
        boolean sellerAccepts = offer.getStatus() == OfferStatus.PENDING
                && user.getRole() == UserRole.SELLER
                && user.getId().equals(offer.getSellerId());
        boolean buyerAcceptsCounter = offer.getStatus() == OfferStatus.COUNTERED
                && user.getRole() == UserRole.BUYER
                && user.getId().equals(offer.getBuyerId());
        if (!sellerAccepts && !buyerAcceptsCounter) {
            return ServiceResult.refused("This request cannot be accepted by this account.");
        }
        if (offer.getKind() == ListingType.LEND
                && (offer.getBorrowStartAt() == null || offer.getBorrowEndAt() == null)) {
            return ServiceResult.refused("This borrow request has no dates.");
        }
        return settle(offer, user.getUsername());
    }

    /**
     * Declines an open request. Only the seller of that listing may do this.
     */
    public ServiceResult decline(String sellerUsername, String offerId) {
        Optional<User> seller = requireSeller(sellerUsername);
        if (seller.isEmpty()) {
            return ServiceResult.refused("This action is only available to the seller.");
        }
        Optional<Offer> found = offers.findById(offerId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no request with the id " + offerId + ".");
        }
        Offer offer = found.get();
        if (!seller.get().getId().equals(offer.getSellerId())) {
            return ServiceResult.refused("This request belongs to another account.");
        }
        if (!offer.getStatus().isOpen()) {
            return ServiceResult.refused("This request is already " + offer.getStatus().getLabel() + ".");
        }
        offer.setStatus(OfferStatus.DECLINED);
        offers.update(offer);
        notifications.send(offer.getBuyerUsername(), "Offer declined",
                "Your request on '" + offer.getListingTitle() + "' was declined.",
                NotificationCategory.OFFER, "listing", offer.getListingId());
        return ServiceResult.ok();
    }

    /**
     * Counters a sale with a new price, or a borrow with a new end time.
     */
    public ServiceResult counter(String sellerUsername, String offerId, Double price, LocalDateTime end) {
        Optional<User> seller = requireSeller(sellerUsername);
        if (seller.isEmpty()) {
            return ServiceResult.refused("This action is only available to the seller.");
        }
        Optional<Offer> found = offers.findById(offerId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no request with the id " + offerId + ".");
        }
        Offer offer = found.get();
        if (!seller.get().getId().equals(offer.getSellerId())) {
            return ServiceResult.refused("This request belongs to another account.");
        }
        if (!offer.getStatus().isOpen()) {
            return ServiceResult.refused("This request is already " + offer.getStatus().getLabel() + ".");
        }
        if (offer.getKind() == ListingType.SELL) {
            if (price == null || price <= 0 || price.isNaN()) {
                return ServiceResult.refused("Enter a price greater than zero.");
            }
            offer.setPrice(price);
        } else if (offer.getKind() == ListingType.LEND) {
            if (offer.getBorrowStartAt() == null || end == null
                    || Duration.between(offer.getBorrowStartAt(), end).compareTo(MINIMUM_BORROW) < 0) {
                return ServiceResult.refused("The borrow must last at least 5 seconds.");
            }
            offer.setBorrowEndAt(end);
        } else {
            return ServiceResult.refused("A giveaway claim is not countered.");
        }
        offer.setStatus(OfferStatus.COUNTERED);
        offers.update(offer);
        String detail = offer.getKind() == ListingType.SELL
                ? "HK$" + offer.getPrice()
                : "until " + offer.getBorrowEndAt();
        notifications.send(offer.getBuyerUsername(), "Offer countered",
                "The seller countered your request on '" + offer.getListingTitle() + "': " + detail + ".",
                NotificationCategory.OFFER, "listing", offer.getListingId());
        return ServiceResult.ok();
    }

    /**
     * Marks a purchased or claimed deal complete, which is what opens the review.
     */
    public ServiceResult markComplete(String buyerUsername, String dealId) {
        Optional<User> buyer = requireBuyer(buyerUsername);
        if (buyer.isEmpty()) {
            return buyerRefusal(buyerUsername);
        }
        Optional<Deal> found = deals.findById(dealId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no deal with the id " + dealId + ".");
        }
        Deal deal = found.get();
        if (!buyer.get().getId().equals(deal.getBuyerId())) {
            return ServiceResult.refused("This deal belongs to another account.");
        }
        if (deal.getDealType() == ListingType.LEND) {
            return ServiceResult.refused("A borrow is finished by returning the item.");
        }
        if (deal.getStatus() != DealStatus.IN_PROGRESS) {
            return ServiceResult.refused("This deal is already " + deal.getStatus().getLabel() + ".");
        }
        ListingStatus next = deal.getDealType() == ListingType.GIVEAWAY
                ? ListingStatus.GIVEN
                : ListingStatus.SOLD;
        ServiceResult[] outcome = new ServiceResult[1];
        database.inTransaction(connection -> {
            Deal current = deals.findById(deal.getId()).orElse(null);
            if (current == null || current.getStatus() != DealStatus.IN_PROGRESS) {
                outcome[0] = ServiceResult.refused("This deal is no longer in progress.");
                return;
            }
            listings.changeStatusIf(current.getListingId(), ListingStatus.RESERVED, next);
            outcome[0] = ServiceResult.ok();
        });
        if (outcome[0] == null || !outcome[0].isSuccess()) {
            return outcome[0] == null
                    ? ServiceResult.refused("This deal is no longer in progress.")
                    : outcome[0];
        }
        new DealService(database, deals, history).recordStatus(deal.getId(), DealStatus.COMPLETED,
                buyer.get().getUsername());
        notifications.send(deal.getSellerUsername(), "Deal completed",
                "@" + buyer.get().getUsername() + " marked '" + deal.getListingTitle()
                        + "' complete.",
                NotificationCategory.DEAL, "deal", deal.getId());
        return ServiceResult.ok();
    }

    /**
     * Returns a borrowed item before it is due.
     */
    public ServiceResult returnItem(String buyerUsername, String dealId) {
        Optional<User> buyer = requireBuyer(buyerUsername);
        if (buyer.isEmpty()) {
            return buyerRefusal(buyerUsername);
        }
        Optional<Deal> found = deals.findById(dealId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no deal with the id " + dealId + ".");
        }
        Deal deal = found.get();
        if (!buyer.get().getId().equals(deal.getBuyerId())) {
            return ServiceResult.refused("This deal belongs to another account.");
        }
        if (deal.getDealType() != ListingType.LEND) {
            return ServiceResult.refused("Only a borrowed item can be returned.");
        }
        if (deal.getStatus() != DealStatus.IN_PROGRESS) {
            return ServiceResult.refused("This deal is already " + deal.getStatus().getLabel() + ".");
        }
        if (deal.getReturnDueAt() != null && !LocalDateTime.now().isBefore(deal.getReturnDueAt())) {
            return ServiceResult.refused("The borrow period has ended.");
        }
        return closeBorrow(deal, buyer.get().getUsername());
    }

    /**
     * Closes borrows whose due instant has passed, and puts the listing back on the market.
     *
     * @return how many borrows were closed
     */
    public int settleExpiredBorrows() {
        int closed = 0;
        LocalDateTime now = LocalDateTime.now();
        for (Deal deal : deals.getAllDeals()) {
            if (deal.getDealType() != ListingType.LEND || deal.getStatus() != DealStatus.IN_PROGRESS) {
                continue;
            }
            if (deal.getReturnDueAt() == null || deal.getReturnDueAt().isAfter(now)) {
                continue;
            }
            if (closeBorrow(deal, null).isSuccess()) {
                closed++;
            }
        }
        return closed;
    }

    /**
     * Writes the buyer's review of a finished deal and updates the seller's average.
     */
    public ServiceResult rateSeller(String buyerUsername, String dealId, int rating, String comment) {
        Optional<User> buyer = requireBuyer(buyerUsername);
        if (buyer.isEmpty()) {
            return buyerRefusal(buyerUsername);
        }
        Optional<Deal> found = deals.findById(dealId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no deal with the id " + dealId + ".");
        }
        Deal deal = found.get();
        if (!buyer.get().getId().equals(deal.getBuyerId())) {
            return ServiceResult.refused("This deal belongs to another account.");
        }
        if (deal.getStatus() != DealStatus.COMPLETED && deal.getStatus() != DealStatus.RETURNED) {
            return ServiceResult.refused("You can review a seller after the deal is finished.");
        }
        if (deal.isRated() || !reviews.getReviewsForDealId(deal.getId()).isEmpty()) {
            return ServiceResult.refused("You have already reviewed this deal.");
        }
        if (rating < 1 || rating > 5) {
            return ServiceResult.refused("Choose a rating from 1 to 5.");
        }
        String text = comment == null ? "" : comment.trim();
        if (text.isEmpty()) {
            return ServiceResult.refused("Write a short review.");
        }
        if (text.length() > MAX_REVIEW_LENGTH) {
            return ServiceResult.refused("The review must be at most " + MAX_REVIEW_LENGTH + " characters.");
        }

        Review review = new Review();
        review.setDealId(deal.getId());
        review.setListingTitle(deal.getListingTitle());
        review.setSellerId(deal.getSellerId());
        review.setSellerUsername(deal.getSellerUsername());
        review.setBuyerId(buyer.get().getId());
        review.setBuyerUsername(buyer.get().getUsername());
        review.setRating(rating);
        review.setComment(text);
        database.inTransaction(connection -> {
            reviews.insert(review);
            deal.setRated(true);
            deals.update(deal);
            reviewService.recalculateSellerRating(deal.getSellerId());
        });
        notifications.send(deal.getSellerUsername(), "New review",
                "@" + buyer.get().getUsername() + " rated you " + rating + " stars on '"
                        + deal.getListingTitle() + "'.",
                NotificationCategory.RATING, "deal", deal.getId());
        return ServiceResult.ok();
    }

    /** Open requests waiting on one seller. */
    public List<Offer> openOffersForSeller(String sellerId) {
        List<Offer> waiting = new ArrayList<>();
        if (sellerId == null) {
            return waiting;
        }
        for (Offer offer : offers.getOffersForUserId(sellerId)) {
            if (sellerId.equals(offer.getSellerId()) && offer.getStatus().isOpen()) {
                waiting.add(offer);
            }
        }
        return waiting;
    }

    /** Every offer or request received on one seller's listings, regardless of its status. */
    public List<Offer> offersReceivedBySeller(String sellerId) {
        List<Offer> received = new ArrayList<>();
        if (sellerId == null) {
            return received;
        }
        for (Offer offer : offers.getOffersForUserId(sellerId)) {
            if (sellerId.equals(offer.getSellerId())) {
                received.add(offer);
            }
        }
        return received;
    }

    /** The number of completed deals where this account was the seller. */
    public long completedDealsForSeller(String sellerId) {
        if (sellerId == null) {
            return 0;
        }
        return deals.getDealsForUserId(sellerId).stream()
                .filter(deal -> sellerId.equals(deal.getSellerId())
                        && deal.getStatus() == DealStatus.COMPLETED)
                .count();
    }

    /** Requests and deals that belong to one buyer. */
    public List<Offer> offersForBuyer(String buyerId) {
        List<Offer> mine = new ArrayList<>();
        if (buyerId == null) {
            return mine;
        }
        for (Offer offer : offers.getOffersForUserId(buyerId)) {
            if (buyerId.equals(offer.getBuyerId())) {
                mine.add(offer);
            }
        }
        return mine;
    }

    private ServiceResult settle(Offer offer, String actorUsername) {
        ListingStatus next = offer.getKind() == ListingType.LEND
                ? ListingStatus.LENT
                : ListingStatus.RESERVED;
        ServiceResult[] outcome = new ServiceResult[1];
        database.inTransaction(connection -> {
            Listing listing = listings.findById(offer.getListingId()).orElse(null);
            if (listing == null || listing.getStatus() != ListingStatus.LIVE) {
                outcome[0] = ServiceResult.refused("This listing is no longer available.");
                return;
            }
            if (!listings.changeStatusIf(listing.getId(), ListingStatus.LIVE, next)) {
                outcome[0] = ServiceResult.refused("This listing is no longer available.");
                return;
            }
            offer.setStatus(OfferStatus.ACCEPTED);
            offers.update(offer);
            Deal deal = openDeal(offer, offer.getBorrowStartAt(), offer.getBorrowEndAt());
            deals.insert(deal);
            history.insert(opening(deal, actorUsername));
            declineOthers(listing.getId(), offer.getId());
            outcome[0] = ServiceResult.ok();
        });
        if (outcome[0] == null || !outcome[0].isSuccess()) {
            return outcome[0] == null
                    ? ServiceResult.refused("This listing is no longer available.")
                    : outcome[0];
        }
        notifications.send(offer.getBuyerUsername(), "Offer accepted",
                "Your request on '" + offer.getListingTitle() + "' was accepted.",
                NotificationCategory.OFFER, "listing", offer.getListingId());
        if (offer.getKind() == ListingType.LEND && offer.getBorrowEndAt() != null) {
            notifications.send(offer.getBuyerUsername(), "Borrow due",
                    "Return '" + offer.getListingTitle() + "' by " + offer.getBorrowEndAt() + ".",
                    NotificationCategory.REMINDER, "listing", offer.getListingId());
        }
        return ServiceResult.ok();
    }

    private ServiceResult closeBorrow(Deal deal, String actorUsername) {
        ServiceResult[] outcome = new ServiceResult[1];
        database.inTransaction(connection -> {
            Deal current = deals.findById(deal.getId()).orElse(null);
            if (current == null || current.getStatus() != DealStatus.IN_PROGRESS) {
                outcome[0] = ServiceResult.refused("This deal is no longer in progress.");
                return;
            }
            listings.changeStatusIf(current.getListingId(), ListingStatus.LENT, ListingStatus.LIVE);
            outcome[0] = ServiceResult.ok();
        });
        if (outcome[0] == null || !outcome[0].isSuccess()) {
            return outcome[0] == null
                    ? ServiceResult.refused("This deal is no longer in progress.")
                    : outcome[0];
        }
        new DealService(database, deals, history).recordStatus(deal.getId(), DealStatus.RETURNED,
                actorUsername);
        String title = actorUsername == null ? "Borrow returned" : "Item returned";
        String body = actorUsername == null
                ? "'" + deal.getListingTitle() + "' was returned because the borrow period ended."
                : "@" + actorUsername + " returned '" + deal.getListingTitle() + "'.";
        notifications.send(deal.getSellerUsername(), title, body, NotificationCategory.DEAL,
                "listing", deal.getListingId());
        if (actorUsername == null) {
            notifications.send(deal.getBuyerUsername(), "Borrow returned",
                    "'" + deal.getListingTitle() + "' was returned automatically.",
                    NotificationCategory.DEAL, "listing", deal.getListingId());
        }
        return ServiceResult.ok();
    }

    private void declineOthers(String listingId, String keptOfferId) {
        for (Offer other : offers.getOpenOffersForListing(listingId)) {
            if (other.getId().equals(keptOfferId)) {
                continue;
            }
            other.setStatus(OfferStatus.DECLINED);
            offers.update(other);
            notifications.send(other.getBuyerUsername(), "Offer declined",
                    "Your request on '" + other.getListingTitle()
                            + "' was declined because the item was taken.",
                    NotificationCategory.OFFER, "listing", listingId);
        }
    }

    private static Offer baseOffer(User buyer, Listing listing) {
        Offer offer = new Offer();
        offer.setListingId(listing.getId());
        offer.setListingTitle(listing.getTitle());
        offer.setBuyerId(buyer.getId());
        offer.setBuyerUsername(buyer.getUsername());
        offer.setSellerId(listing.getSellerId());
        offer.setSellerUsername(listing.getSellerUsername());
        offer.setKind(listing.getType());
        offer.setStatus(OfferStatus.PENDING);
        return offer;
    }

    private static Deal openDeal(Offer offer, LocalDateTime start, LocalDateTime end) {
        Deal deal = new Deal();
        deal.setListingId(offer.getListingId());
        deal.setListingTitle(offer.getListingTitle());
        deal.setBuyerId(offer.getBuyerId());
        deal.setBuyerUsername(offer.getBuyerUsername());
        deal.setSellerId(offer.getSellerId());
        deal.setSellerUsername(offer.getSellerUsername());
        deal.setDealType(offer.getKind());
        deal.setStatus(DealStatus.IN_PROGRESS);
        deal.setOfferPrice(offer.getPrice());
        if (start != null) {
            deal.setBorrowStart(start.toLocalDate());
            deal.setReturnDueAt(end);
        }
        if (end != null) {
            deal.setBorrowEnd(end.toLocalDate());
            deal.setReturnDueAt(end);
        }
        return deal;
    }

    private static DealStatusChange opening(Deal deal, String actorUsername) {
        DealStatusChange change = new DealStatusChange();
        change.setDealId(deal.getId());
        change.setStatus(DealStatus.IN_PROGRESS);
        change.setActorUsername(actorUsername);
        return change;
    }

    private ServiceResult openRequest(User buyer, Listing listing) {
        for (Offer existing : offers.getOffersForListing(listing.getId())) {
            if (buyer.getId().equals(existing.getBuyerId()) && existing.getStatus().isOpen()) {
                return ServiceResult.refused("You already have an open request on this listing.");
            }
        }
        return null;
    }

    private Optional<Listing> requireLive(String listingId, ListingType type) {
        Optional<Listing> found = listings.findById(listingId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Listing listing = found.get();
        if (listing.getStatus() != ListingStatus.LIVE || listing.getType() != type) {
            return Optional.empty();
        }
        return found;
    }

    private ServiceResult liveRefusal(String listingId, ListingType type) {
        Optional<Listing> found = listings.findById(listingId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no listing with the id " + listingId + ".");
        }
        Listing listing = found.get();
        if (listing.getType() != type) {
            return ServiceResult.refused("This action does not apply to this listing.");
        }
        return ServiceResult.refused("This listing is no longer available.");
    }

    private Optional<User> requireBuyer(String username) {
        Optional<User> found = users.findByUsername(username);
        if (found.isEmpty() || !found.get().isActive() || found.get().getRole() != UserRole.BUYER) {
            return Optional.empty();
        }
        return found;
    }

    private ServiceResult buyerRefusal(String username) {
        Optional<User> found = users.findByUsername(username);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no account with the username " + username + ".");
        }
        if (!found.get().isActive()) {
            return ServiceResult.refused("This account has been deactivated.");
        }
        return ServiceResult.refused("This action is only available to a buyer.");
    }

    private Optional<User> requireSeller(String username) {
        Optional<User> found = users.findByUsername(username);
        if (found.isEmpty() || !found.get().isActive() || found.get().getRole() != UserRole.SELLER) {
            return Optional.empty();
        }
        return found;
    }

    private static boolean sameAccount(User buyer, Listing listing) {
        return buyer.getId() != null && buyer.getId().equals(listing.getSellerId());
    }
}
