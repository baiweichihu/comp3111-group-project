package com.hkust.marketplace.utils;

import com.hkust.marketplace.models.User;

/**
 * Holds the account that is signed in for the current run.
 *
 * <p>A session lasts as long as the process does: signing in sets the account, signing out clears
 * it, and closing the application ends it. There is no token and no remote server to authenticate
 * against — the program is a single-user desktop application whose data sits in one SQLite file, so
 * the check that admits a user belongs to {@code AuthService} and not here.
 *
 * <p>An account deactivated while it is signed in keeps this session. BR-25 asks for its next
 * request to be refused, and the service performing that request decides it; a screen that needs to
 * be sure of the state re-reads the account through {@code UserService}.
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
        return currentUser != null && currentUser.getRole() == com.hkust.marketplace.models.UserRole.BUYER;
    }

    public static boolean isSeller() {
        return currentUser != null && currentUser.getRole() == com.hkust.marketplace.models.UserRole.SELLER;
    }

    public static boolean isAdmin() {
        return currentUser != null && currentUser.getRole() == com.hkust.marketplace.models.UserRole.ADMIN;
    }
}
