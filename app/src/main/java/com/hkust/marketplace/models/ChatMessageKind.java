package com.hkust.marketplace.models;

/**
 * What a chat line is.
 *
 * <p>{@link #TEXT} is an ordinary message. {@link #OFFER} is a formal offer or borrow request sent
 * from the same thread, kept in the history so it can be found again later.
 */
public enum ChatMessageKind {
    TEXT,
    OFFER
}
