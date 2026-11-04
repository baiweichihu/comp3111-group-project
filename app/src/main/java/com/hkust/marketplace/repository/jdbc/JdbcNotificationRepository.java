package com.hkust.marketplace.repository.jdbc;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.Notification;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.repository.NotificationRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The {@code notifications} table of 9.3.6.
 *
 * <p>Rows are addressed by recipient username, not by identifier (see the interface). The stored
 * form of a username is lower case, as everywhere else (1.2.3).
 */
public final class JdbcNotificationRepository extends JdbcRepository implements NotificationRepository {

    private static final String COLUMNS = "id, username, title, message, category, timestamp, "
            + "is_read, target_type, target_id";

    private static final String INSERT = "INSERT INTO notifications (" + COLUMNS
            + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    /**
     * @param database the open database
     */
    public JdbcNotificationRepository(Database database) {
        super(database);
    }

    @Override
    public List<Notification> getNotificationsFor(String username) {
        if (username == null || username.isBlank()) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM notifications WHERE username = ?"
                + " ORDER BY timestamp DESC", JdbcNotificationRepository::map, stored(username));
    }

    @Override
    public List<Notification> getNotificationsFor(String username, NotificationCategory category) {
        if (username == null || username.isBlank() || category == null) {
            return getNotificationsFor(username);
        }
        return query("SELECT " + COLUMNS + " FROM notifications WHERE username = ? AND category = ?"
                        + " ORDER BY timestamp DESC", JdbcNotificationRepository::map,
                stored(username), name(category));
    }

    @Override
    public Optional<Notification> findById(String id) {
        return queryOne("SELECT " + COLUMNS + " FROM notifications WHERE id = ?",
                JdbcNotificationRepository::map, id);
    }

    @Override
    public int countUnread(String username) {
        if (username == null || username.isBlank()) {
            return 0;
        }
        return (int) count("SELECT COUNT(*) FROM notifications WHERE username = ? AND is_read = 0",
                stored(username));
    }

    @Override
    public void insert(Notification notification) {
        database.inTransaction(connection -> {
            if (notification.getId() == null) {
                notification.setId(ids.nextId("notification"));
            }
            update(INSERT,
                    notification.getId(), stored(notification.getUsername()),
                    notification.getTitle(), notification.getMessage(),
                    name(notification.getCategory()), iso(notification.getTimestamp()),
                    flagValue(notification.isRead()), notification.getTargetType(),
                    notification.getTargetId());
        });
    }

    /* Marking a read notification read again is a no-op rather than an error: 3.6.3 offers the
     * action on every row, and a second click on an already read one is not a mistake worth a
     * message. */
    @Override
    public void markRead(String id) {
        update("UPDATE notifications SET is_read = 1 WHERE id = ? AND is_read = 0", id);
    }

    @Override
    public void markAllRead(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        update("UPDATE notifications SET is_read = 1 WHERE username = ?", stored(username));
    }

    @Override
    public void removeFor(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        update("DELETE FROM notifications WHERE username = ?", stored(username));
    }

    private static String stored(String username) {
        return username == null ? null : username.trim().toLowerCase(Locale.ROOT);
    }

    private static Notification map(ResultSet rows) throws SQLException {
        Notification notification = new Notification();
        notification.setId(rows.getString("id"));
        notification.setUsername(rows.getString("username"));
        notification.setTitle(rows.getString("title"));
        notification.setMessage(rows.getString("message"));
        notification.setCategory(enumValue(NotificationCategory.class, rows, "category"));
        notification.setTimestamp(dateTime(rows, "timestamp"));
        notification.setRead(flag(rows, "is_read"));
        notification.setTargetType(rows.getString("target_type"));
        notification.setTargetId(rows.getString("target_id"));
        return notification;
    }
}
