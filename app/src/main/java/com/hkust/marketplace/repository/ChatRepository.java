package com.hkust.marketplace.repository;

import com.hkust.marketplace.models.ChatMessage;
import com.hkust.marketplace.models.ChatThread;

import java.util.List;
import java.util.Optional;

/**
 * Access to buyer-seller chat. Messages are inserted and never deleted.
 */
public interface ChatRepository {

    /** The thread one buyer already has on one listing, if any. */
    Optional<ChatThread> findThread(String listingId, String buyerId);

    Optional<ChatThread> findThreadById(String threadId);

    /** Every thread about one listing, newest first. */
    List<ChatThread> threadsForListing(String listingId);

    void insertThread(ChatThread thread);

    /** Every message in a thread, oldest first. */
    List<ChatMessage> messages(String threadId);

    /**
     * Messages in one thread whose text contains the keyword, ignoring case.
     * A blank keyword returns every message.
     */
    List<ChatMessage> search(String threadId, String keyword);

    void insertMessage(ChatMessage message);
}
