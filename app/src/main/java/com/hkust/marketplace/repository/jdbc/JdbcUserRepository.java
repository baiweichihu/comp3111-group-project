package com.hkust.marketplace.repository.jdbc;

import com.hkust.marketplace.db.DataAccessException;
import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.UserRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The {@code users} table of 9.3.1.
 *
 * <p>Statements are built from {@link #COLUMNS} so that the column list of an INSERT and the column
 * list of a SELECT cannot drift apart.
 */
public final class JdbcUserRepository extends JdbcRepository implements UserRepository {

    private static final String COLUMNS = "id, username, full_name, password_hash, role, "
            + "residence_hall, bio, preferred_meetup, active, created_at, average_rating, rating_count";

    private static final String INSERT = "INSERT INTO users (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, "
            + "?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE = "UPDATE users SET username = ?, full_name = ?, "
            + "password_hash = ?, role = ?, residence_hall = ?, bio = ?, preferred_meetup = ?, "
            + "active = ?, created_at = ?, average_rating = ?, rating_count = ? WHERE id = ?";

    /**
     * @param database the open database
     */
    public JdbcUserRepository(Database database) {
        super(database);
    }

    @Override
    public boolean usernameExists(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        return count("SELECT COUNT(*) FROM users WHERE username = ?", stored(username)) > 0;
    }

    @Override
    public Optional<User> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return queryOne("SELECT " + COLUMNS + " FROM users WHERE username = ?",
                JdbcUserRepository::map, stored(username));
    }

    @Override
    public Optional<User> findById(String id) {
        return queryOne("SELECT " + COLUMNS + " FROM users WHERE id = ?", JdbcUserRepository::map, id);
    }

    @Override
    public List<User> getAllUsers() {
        return query("SELECT " + COLUMNS + " FROM users ORDER BY created_at DESC",
                JdbcUserRepository::map);
    }

    @Override
    public List<User> getUsersByRole(UserRole role) {
        return query("SELECT " + COLUMNS + " FROM users WHERE role = ? ORDER BY created_at DESC",
                JdbcUserRepository::map, name(role));
    }

    @Override
    public int countAllUsers() {
        return (int) count("SELECT COUNT(*) FROM users");
    }

    @Override
    public void insert(User user) {
        database.inTransaction(connection -> {
            if (user.getId() == null) {
                user.setId(ids.nextId("user"));
            }
            user.setUsername(stored(user.getUsername()));
            update(INSERT,
                    user.getId(), user.getUsername(), user.getFullName(), user.getPasswordHash(),
                    name(user.getRole()), user.getResidenceHall(), user.getBio(),
                    user.getPreferredMeetup(), flagValue(user.isActive()), iso(user.getCreatedAt()),
                    user.getAverageRating(), user.getRatingCount());
        });
    }

    @Override
    public void update(User user) {
        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException(
                    "Writing back an account needs the id of a stored row (9.3.12).");
        }
        int touched = update(UPDATE,
                user.getUsername(), user.getFullName(), user.getPasswordHash(), name(user.getRole()),
                user.getResidenceHall(), user.getBio(), user.getPreferredMeetup(),
                flagValue(user.isActive()), iso(user.getCreatedAt()), user.getAverageRating(),
                user.getRatingCount(), user.getId());
        if (touched == 0) {
            throw new DataAccessException("No account with id " + user.getId() + " to write back.");
        }
    }

    @Override
    public void removeById(String id) {
        update("DELETE FROM users WHERE id = ?", id);
    }

    /* 1.2.3 Usernames are stored in lower case and matched that way, so a login typed with capitals
     * finds the account and a registration typed with capitals collides with it. */
    private static String stored(String username) {
        return username == null ? null : username.trim().toLowerCase(Locale.ROOT);
    }

    /* 9.8.2 A row never goes through the User(username, fullName, password, role) constructor: that
     * one hashes its password argument, so a stored hash would be hashed a second time and the
     * account could never sign in again. The empty constructor plus setPasswordHash is the only
     * correct way in. */
    private static User map(ResultSet rows) throws SQLException {
        User user = new User();
        user.setId(rows.getString("id"));
        user.setUsername(rows.getString("username"));
        user.setFullName(rows.getString("full_name"));
        user.setPasswordHash(rows.getString("password_hash"));
        user.setRole(enumValue(UserRole.class, rows, "role"));
        user.setResidenceHall(rows.getString("residence_hall"));
        user.setBio(rows.getString("bio"));
        user.setPreferredMeetup(rows.getString("preferred_meetup"));
        user.setActive(flag(rows, "active"));
        user.setCreatedAt(dateTime(rows, "created_at"));
        user.setAverageRating(rows.getDouble("average_rating"));
        user.setRatingCount(rows.getInt("rating_count"));
        return user;
    }
}
