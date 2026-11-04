package com.hkust.marketplace.services;

import com.hkust.marketplace.models.Notification;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.repository.NotificationRepository;

import java.util.List;

/**
 * Sending and reading the notification board (9.5.7, Task 3.6).
 *
 * <p>Every rule that has to tell somebody something calls {@link #send}. Keeping that in one place
 * means the recipient, the category and the record a click opens are decided the same way each
 * time, and that a change of wording is one edit rather than one per caller.
 *
 * <p>The category is the only thing that decides which board a notification appears on: an
 * administrator's board shows the four categories {@link NotificationCategory#adminCategories()}
 * names, buyers and sellers see theirs (UC-C2 step 3).
 *
 * <p>Nothing here writes business rules of its own — whether an account should be told about a
 * decision is decided by the service that makes the decision, which then calls this one.
 */
public final class NotificationService {

    private final NotificationRepository notifications;

    /**
     * @param notifications the store this service reads and writes; never null
     */
    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    /**
     * Tells one account something, without a record to open.
     *
     * @param username the recipient's login name; ignored when null or blank
     * @param title    one-line summary shown in the list
     * @param message  the body, naming what happened
     * @param category the board it belongs to; must not be null
     */
    public void send(String username, String title, String message, NotificationCategory category) {
        send(username, title, message, category, null, null);
    }

    /**
     * Tells one account something, with the record that a click on it opens.
     *
     * <p>The target is stored as two text fields rather than as a reference, because the records
     * notifications point at are unrelated — a listing, an account, a report — and a target that
     * has since been deleted is a normal case the screen already handles (3.6.5).
     *
     * @param username   the recipient's login name; ignored when null or blank
     * @param title      one-line summary shown in the list
     * @param message    the body, naming what happened
     * @param category   the board it belongs to; must not be null
     * @param targetType the kind of record to open, such as {@code "listing"}; may be null
     * @param targetId   the identifier of that record; may be null
     */
    public void send(String username, String title, String message, NotificationCategory category,
                     String targetType, String targetId) {
        if (username == null || username.isBlank()) {
            return;
        }
        Notification notification = new Notification(username, title, message, category);
        notification.setTargetType(targetType);
        notification.setTargetId(targetId);
        notifications.insert(notification);
    }

    /**
     * One account's notifications, newest first.
     *
     * @param username the recipient's login name; an unknown name yields an empty list
     */
    public List<Notification> forUser(String username) {
        return notifications.getNotificationsFor(username);
    }

    /**
     * One account's notifications of one category, newest first (1.2.18).
     *
     * @param username the recipient's login name
     * @param category the category to keep, or null for every category
     */
    public List<Notification> forUser(String username, NotificationCategory category) {
        if (category == null) {
            return notifications.getNotificationsFor(username);
        }
        return notifications.getNotificationsFor(username, category);
    }

    /**
     * How many of an account's notifications are still unread; the badge of 3.6.6.
     *
     * @param username the recipient's login name
     */
    public int countUnread(String username) {
        return notifications.countUnread(username);
    }

    /**
     * Marks one notification read (1.2.17). Marking a read one again changes nothing.
     *
     * @param notificationId the identifier of the notification
     */
    public void markRead(String notificationId) {
        notifications.markRead(notificationId);
    }

    /**
     * Marks every notification of one account read (1.2.17).
     *
     * @param username the recipient's login name
     */
    public void markAllRead(String username) {
        notifications.markAllRead(username);
    }

    /**
     * Removes every notification of one account, which its permanent deletion does (1.2.19, BR-27).
     *
     * <p>Not a screen action: nothing in the interface deletes a notification. It belongs here
     * because {@code UserService} removes the board as part of the deletion, and it runs inside the
     * transaction that deletion opens.
     *
     * @param username the recipient's login name
     */
    public void removeFor(String username) {
        notifications.removeFor(username);
    }
}
