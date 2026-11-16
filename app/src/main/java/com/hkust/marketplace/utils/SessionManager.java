package com.hkust.marketplace.utils;

import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;

import java.util.Optional;
import java.util.function.Function;

/**
 * Holds the account that is signed in for the current run.
 *
 * <p>A session lasts as long as the process does: signing in sets the account, signing out clears
 * it, and closing the application ends it. There is no token and no remote server to authenticate
 * against — the program is a single-user desktop application whose data sits in one SQLite file, so
 * the check that admits a user belongs to {@code AuthService} and not here.
 *
 * <p>An account deactivated while it is signed in keeps this session only until the next request:
 * {@link #refresh(Function)} re-reads it through the caller's own repository and clears the session
 * when the row is gone or inactive (BR-25). The re-read is one per guarded request, not a poll.
 */
public class SessionManager {
    private static User currentUser;

    public static void login(User user) {
        currentUser = user;
    }

    public static void logout() {
        currentUser = null;
    }

    public static User getCurrentUser() {
        return currentUser;
    }

    public static boolean isLoggedIn() {
        return currentUser != null;
    }

    public static boolean isBuyer() {
        return currentUser != null && currentUser.getRole() == UserRole.BUYER;
    }

    public static boolean isSeller() {
        return currentUser != null && currentUser.getRole() == UserRole.SELLER;
    }

    public static boolean isAdmin() {
        return currentUser != null && currentUser.getRole() == UserRole.ADMIN;
    }

    /**
     * Re-reads the signed-in account and ends the session when it may no longer act (2.2.3, BR-25).
     *
     * <p>The stored row wins over the copy the session holds, so a name or role corrected while
     * somebody is signed in is picked up on their next request. An account that was deleted, or
     * deactivated (BR-15), signs out instead.
     *
     * @param accounts reads an account by username; null leaves the session untouched, which is the
     *                 shape a test that wires no repository relies on
     * @return true when the session still stands, false when it was cleared here
     */
    public static boolean refresh(Function<String, Optional<User>> accounts) {
        User session = currentUser;
        if (session == null) {
            return false;
        }
        if (accounts == null) {
            return true;
        }
        Optional<User> stored = accounts.apply(session.getUsername());
        if (stored.isEmpty() || !stored.get().isActive()) {
            logout();
            return false;
        }
        currentUser = stored.get();
        return true;
    }
}
