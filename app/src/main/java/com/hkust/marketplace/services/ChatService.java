package com.hkust.marketplace.services;

import com.hkust.marketplace.models.ChatMessage;
import com.hkust.marketplace.models.ChatMessageKind;
import com.hkust.marketplace.models.ChatThread;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.ChatRepository;
import com.hkust.marketplace.repository.ListingRepository;
import com.hkust.marketplace.repository.UserRepository;

import java.util.List;
import java.util.Optional;

/**
 * The private chat on a listing (Task 1.5).
 *
 * <p>Either participant may write. Nothing here deletes a message: the history stays so it can be
 * searched. A buyer session cannot open a thread that belongs to another buyer, and a seller
 * session cannot write on a listing they do not own.
 */
public final class ChatService {

    private static final int MAX_BODY = 2000;

    private final UserRepository users;
    private final ListingRepository listings;
    private final ChatRepository chats;
    private final NotificationService notifications;

    public ChatService(UserRepository users, ListingRepository listings, ChatRepository chats,
                       NotificationService notifications) {
        this.users = users;
        this.listings = listings;
        this.chats = chats;
        this.notifications = notifications;
    }

    /**
     * The buyer's thread on a listing, created the first time it is opened.
     */
    public ServiceResult openForBuyer(String buyerUsername, String listingId) {
        Optional<User> buyer = users.findByUsername(buyerUsername);
        if (buyer.isEmpty() || buyer.get().getRole() != UserRole.BUYER || !buyer.get().isActive()) {
            return ServiceResult.refused("This action is only available to a buyer.");
        }
        Optional<Listing> listing = listings.findById(listingId);
        if (listing.isEmpty()) {
            return ServiceResult.refused("There is no listing with the id " + listingId + ".");
        }
        if (buyer.get().getId().equals(listing.get().getSellerId())) {
            return ServiceResult.refused("You cannot chat on your own listing.");
        }
        Optional<ChatThread> existing = chats.findThread(listingId, buyer.get().getId());
        if (existing.isPresent()) {
            return ServiceResult.ok();
        }
        ChatThread thread = new ChatThread();
        thread.setListingId(listing.get().getId());
        thread.setListingTitle(listing.get().getTitle());
        thread.setBuyerId(buyer.get().getId());
        thread.setBuyerUsername(buyer.get().getUsername());
        thread.setSellerId(listing.get().getSellerId());
        thread.setSellerUsername(listing.get().getSellerUsername());
        chats.insertThread(thread);
        return ServiceResult.ok();
    }

    /**
     * Opens the conversation linked to a buyer's request, creating it when needed.
     * Only the seller who owns the listing may open this thread.
     */
    public ServiceResult openForSeller(String sellerUsername, String listingId, String buyerUsername) {
        Optional<User> seller = users.findByUsername(sellerUsername);
        if (seller.isEmpty() || seller.get().getRole() != UserRole.SELLER || !seller.get().isActive()) {
            return ServiceResult.refused("This action is only available to a seller.");
        }
        Optional<Listing> listing = listings.findById(listingId);
        if (listing.isEmpty()) {
            return ServiceResult.refused("There is no listing with the id " + listingId + ".");
        }
        if (!seller.get().getId().equals(listing.get().getSellerId())) {
            return ServiceResult.refused("This listing belongs to another account.");
        }
        Optional<User> buyer = users.findByUsername(buyerUsername);
        if (buyer.isEmpty() || buyer.get().getRole() != UserRole.BUYER || !buyer.get().isActive()) {
            return ServiceResult.refused("This chat is not available for that buyer.");
        }
        if (seller.get().getId().equals(buyer.get().getId())) {
            return ServiceResult.refused("You cannot chat with yourself.");
        }
        if (chats.findThread(listingId, buyer.get().getId()).isPresent()) {
            return ServiceResult.ok();
        }
        ChatThread thread = new ChatThread();
        thread.setListingId(listing.get().getId());
        thread.setListingTitle(listing.get().getTitle());
        thread.setBuyerId(buyer.get().getId());
        thread.setBuyerUsername(buyer.get().getUsername());
        thread.setSellerId(seller.get().getId());
        thread.setSellerUsername(seller.get().getUsername());
        chats.insertThread(thread);
        return ServiceResult.ok();
    }

    public Optional<ChatThread> threadForBuyer(String buyerUsername, String listingId) {
        Optional<User> buyer = users.findByUsername(buyerUsername);
        if (buyer.isEmpty()) {
            return Optional.empty();
        }
        return chats.findThread(listingId, buyer.get().getId());
    }

    /**
     * Finds a request's chat only when the caller owns its listing and the buyer is active.
     */
    public Optional<ChatThread> threadForSeller(String sellerUsername, String listingId,
                                                String buyerUsername) {
        Optional<User> seller = users.findByUsername(sellerUsername);
        Optional<Listing> listing = listings.findById(listingId);
        Optional<User> buyer = users.findByUsername(buyerUsername);
        if (seller.isEmpty() || seller.get().getRole() != UserRole.SELLER || !seller.get().isActive()
                || listing.isEmpty() || !seller.get().getId().equals(listing.get().getSellerId())
                || buyer.isEmpty() || buyer.get().getRole() != UserRole.BUYER || !buyer.get().isActive()) {
            return Optional.empty();
        }
        return chats.findThread(listingId, buyer.get().getId());
    }

    public Optional<ChatThread> findThread(String threadId) {
        return chats.findThreadById(threadId);
    }

    public List<ChatThread> threadsForListing(String listingId) {
        return chats.threadsForListing(listingId);
    }

    /**
     * Appends a message when the sender is the buyer or the seller of that thread.
     */
    public ServiceResult post(String actorUsername, String threadId, String body, ChatMessageKind kind) {
        Optional<ChatThread> found = chats.findThreadById(threadId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no chat for this listing.");
        }
        ChatThread thread = found.get();
        Optional<User> actor = users.findByUsername(actorUsername);
        if (actor.isEmpty() || !actor.get().isActive()) {
            return ServiceResult.refused("Sign in to send a message.");
        }
        if (!participant(actor.get(), thread)) {
            return ServiceResult.refused("This chat belongs to another account.");
        }
        String text = body == null ? "" : body.trim();
        if (text.isEmpty()) {
            return ServiceResult.refused("Write a message first.");
        }
        if (text.length() > MAX_BODY) {
            return ServiceResult.refused("A message must be at most " + MAX_BODY + " characters.");
        }
        ChatMessage message = new ChatMessage();
        message.setThreadId(thread.getId());
        message.setSenderUsername(actor.get().getUsername());
        message.setBody(text);
        message.setKind(kind == null ? ChatMessageKind.TEXT : kind);
        chats.insertMessage(message);

        String other = actor.get().getUsername().equalsIgnoreCase(thread.getBuyerUsername())
                ? thread.getSellerUsername()
                : thread.getBuyerUsername();
        notifications.send(other, "New message",
                "@" + actor.get().getUsername() + " wrote on '" + thread.getListingTitle() + "'.",
                NotificationCategory.CHAT, "listing", thread.getListingId());
        return ServiceResult.ok();
    }

    /**
     * The thread's history, or the lines that contain {@code keyword}.
     */
    public List<ChatMessage> search(String actorUsername, String threadId, String keyword) {
        Optional<ChatThread> found = chats.findThreadById(threadId);
        if (found.isEmpty()) {
            return List.of();
        }
        Optional<User> actor = users.findByUsername(actorUsername);
        if (actor.isEmpty() || !participant(actor.get(), found.get())) {
            return List.of();
        }
        return chats.search(threadId, keyword);
    }

    private static boolean participant(User user, ChatThread thread) {
        if (user.getRole() == UserRole.BUYER) {
            return user.getId().equals(thread.getBuyerId());
        }
        if (user.getRole() == UserRole.SELLER) {
            return user.getId().equals(thread.getSellerId());
        }
        return false;
    }
}
