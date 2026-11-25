package com.hkust.marketplace.models;

import java.time.LocalDateTime;

/**
 * One line in a chat thread. Rows are appended and never rewritten.
 */
public class ChatMessage {

    private String id;
    private String threadId;
    private String senderUsername;
    private String body;
    private LocalDateTime sentAt;
    private ChatMessageKind kind;

    public ChatMessage() {
        this.sentAt = LocalDateTime.now();
        this.kind = ChatMessageKind.TEXT;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getThreadId() { return threadId; }
    public void setThreadId(String threadId) { this.threadId = threadId; }

    public String getSenderUsername() { return senderUsername; }
    public void setSenderUsername(String senderUsername) { this.senderUsername = senderUsername; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }

    public ChatMessageKind getKind() { return kind; }
    public void setKind(ChatMessageKind kind) { this.kind = kind; }
}
