package com.hkust.marketplace.repository;

import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;

import java.util.List;
import java.util.Optional;

/**
 * Single-table access to accounts (9.4.1).
 *
 * <p>Reads and writes only (9.4.2): no rule about what a caller may do with an account lives here.
 * Registration, deactivation, deletion and the checks in front of a deletion are the work of the
 * service layer, because each of them involves more than one table or more than one rule.
 *
 * <p>Usernames are stored and matched in lower case (1.2.3), so {@link #findByUsername(String)}
 * accepts any casing and {@link #usernameExists(String)} answers for any casing.
 */
public interface UserRepository extends AccountLookup {

    /** Tells whether a login name is taken, ignoring case. */
    boolean usernameExists(String username);

    /** Finds an account by login name, ignoring case; see {@link AccountLookup}. */
    @Override
    Optional<User> findByUsername(String username);

    /** Finds an account by record identifier, which is what other tables point at (9.3.12). */
    Optional<User> findById(String id);

    /** Every account, in no particular order. */
    List<User> getAllUsers();

    /** The accounts of one role; the administrator list asks for BUYER and SELLER (BR-18). */
    List<User> getUsersByRole(UserRole role);

    /** How many accounts exist, which is what the seed step of 9.7 checks before writing. */
    int countAllUsers();

    /**
     * Stores a new account, assigning its identifier when it has none.
     *
     * @param user the account; its password hash must already be the stored form (BR-4)
     */
    void insert(User user);

    /**
     * Writes back an existing account.
     *
     * @param user the account, carrying the identifier of a stored row
     */
    void update(User user);

    /**
     * Deletes one account and nothing else.
     *
     * <p>Listings, deals, reviews and offers are left alone on purpose (9.3.8 / BR-27); the service
     * removes the notifications and writes the audit entry in the same transaction (9.5.9).
     */
    void removeById(String id);
}
