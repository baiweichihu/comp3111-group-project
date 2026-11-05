package com.hkust.marketplace.repository;

import com.hkust.marketplace.models.User;

import java.util.Optional;

/**
 * The one query that signing in performs: find the account a username stands for.
 *
 * <p>Declared separately from {@link UserRepository} so that {@code AuthService} depends on the
 * lookup alone rather than on the whole account table. {@code UserRepository} extends this
 * interface, so the production wiring passes the repository as it is, while a test can pass a map
 * of accounts without writing a repository implementation.
 */
@FunctionalInterface
public interface AccountLookup {

    /**
     * Finds an account by login name, ignoring case.
     *
     * @param username the name as typed, possibly with surrounding spaces or in the wrong case
     * @return the account, or empty when no account answers to that name
     */
    Optional<User> findByUsername(String username);
}
