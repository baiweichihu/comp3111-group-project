package com.hkust.marketplace.repository;

import com.hkust.marketplace.models.Notification;
import com.hkust.marketplace.models.NotificationCategory;

import java.util.List;
import java.util.Optional;

/**
 * Access to the notification board (9.4.1).
 *
 * <p>Notifications belong to a recipient by username rather than by identifier: an account is the
 * only thing that can receive one, the name is what the row prints, and BR-27 removes a deleted
 * account's notifications, so there is no record to keep pointing at (9.3.8).
 */
public interface NotificationRepository {

    /** One recipient's notifications, newest first. */
    List<Notification> getNotificationsFor(String username);

    /** One recipient's notifications of one category, newest first (1.2.18). */
    List<Notification> getNotificationsFor(String username, NotificationCategory category);

    /** Finds one notification. */
    Optional<Notification> findById(String id);

    /** How many of a recipient's notifications are still unread; the badge of 3.6.6. */
    int countUnread(String username);

    /** Stores a new notification, assigning its identifier when absent. */
    void insert(Notification notification);

    /** Marks one notification read (1.2.17). Marking a read one read again changes nothing. */
    void markRead(String id);

    /** Marks every notification of one recipient read (1.2.17). */
    void markAllRead(String username);

    /** Deletes every notification of one recipient, which a permanent account deletion does (1.2.19). */
    void removeFor(String username);
}
