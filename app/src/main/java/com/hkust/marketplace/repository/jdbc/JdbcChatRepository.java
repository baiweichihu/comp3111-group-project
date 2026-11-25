package com.hkust.marketplace.repository.jdbc;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.ChatMessage;
import com.hkust.marketplace.models.ChatMessageKind;
import com.hkust.marketplace.models.ChatThread;
import com.hkust.marketplace.repository.ChatRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The {@code chat_threads} and {@code chat_messages} tables.
 */
public final class JdbcChatRepository extends JdbcRepository implements ChatRepository {

    private static final String THREAD_COLUMNS = "id, listing_id, listing_title, buyer_id, "
            + "buyer_username, seller_id, seller_username, created_at";

    private static final String MESSAGE_COLUMNS = "id, thread_id, sender_username, body, sent_at, kind";

    public JdbcChatRepository(Database database) {
        super(database);
    }

    @Override
    public Optional<ChatThread> findThread(String listingId, String buyerId) {
        if (listingId == null || buyerId == null) {
            return Optional.empty();
        }
        return queryOne("SELECT " + THREAD_COLUMNS + " FROM chat_threads WHERE listing_id = ?"
                + " AND buyer_id = ?", JdbcChatRepository::mapThread, listingId, buyerId);
    }

    @Override
    public Optional<ChatThread> findThreadById(String threadId) {
        if (threadId == null) {
            return Optional.empty();
        }
        return queryOne("SELECT " + THREAD_COLUMNS + " FROM chat_threads WHERE id = ?",
                JdbcChatRepository::mapThread, threadId);
    }

    @Override
    public List<ChatThread> threadsForListing(String listingId) {
        if (listingId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + THREAD_COLUMNS + " FROM chat_threads WHERE listing_id = ?"
                + " ORDER BY created_at DESC", JdbcChatRepository::mapThread, listingId);
    }

    @Override
    public void insertThread(ChatThread thread) {
        database.inTransaction(connection -> {
            if (thread.getId() == null) {
                thread.setId(ids.nextId("chat"));
            }
            update("INSERT INTO chat_threads (" + THREAD_COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    thread.getId(), thread.getListingId(), thread.getListingTitle(),
                    thread.getBuyerId(), thread.getBuyerUsername(), thread.getSellerId(),
                    thread.getSellerUsername(), iso(thread.getCreatedAt()));
        });
    }

    @Override
    public List<ChatMessage> messages(String threadId) {
        if (threadId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + MESSAGE_COLUMNS + " FROM chat_messages WHERE thread_id = ?"
                + " ORDER BY sent_at, id", JdbcChatRepository::mapMessage, threadId);
    }

    @Override
    public List<ChatMessage> search(String threadId, String keyword) {
        if (threadId == null) {
            return new ArrayList<>();
        }
        String pattern = contains(keyword);
        if (pattern == null) {
            return messages(threadId);
        }
        return query("SELECT " + MESSAGE_COLUMNS + " FROM chat_messages WHERE thread_id = ?"
                        + " AND lower(body) LIKE ? ORDER BY sent_at, id",
                JdbcChatRepository::mapMessage, threadId, pattern);
    }

    @Override
    public void insertMessage(ChatMessage message) {
        database.inTransaction(connection -> {
            if (message.getId() == null) {
                message.setId(ids.nextId("message"));
            }
            update("INSERT INTO chat_messages (" + MESSAGE_COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?)",
                    message.getId(), message.getThreadId(), message.getSenderUsername(),
                    message.getBody(), iso(message.getSentAt()), name(message.getKind()));
        });
    }

    private static ChatThread mapThread(ResultSet rows) throws SQLException {
        ChatThread thread = new ChatThread();
        thread.setId(rows.getString("id"));
        thread.setListingId(rows.getString("listing_id"));
        thread.setListingTitle(rows.getString("listing_title"));
        thread.setBuyerId(rows.getString("buyer_id"));
        thread.setBuyerUsername(rows.getString("buyer_username"));
        thread.setSellerId(rows.getString("seller_id"));
        thread.setSellerUsername(rows.getString("seller_username"));
        thread.setCreatedAt(dateTime(rows, "created_at"));
        return thread;
    }

    private static ChatMessage mapMessage(ResultSet rows) throws SQLException {
        ChatMessage message = new ChatMessage();
        message.setId(rows.getString("id"));
        message.setThreadId(rows.getString("thread_id"));
        message.setSenderUsername(rows.getString("sender_username"));
        message.setBody(rows.getString("body"));
        message.setSentAt(dateTime(rows, "sent_at"));
        message.setKind(enumValue(ChatMessageKind.class, rows, "kind"));
        return message;
    }
}
