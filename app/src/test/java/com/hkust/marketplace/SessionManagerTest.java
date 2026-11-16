package com.hkust.marketplace;

import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.utils.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// What these tests pin down: who the screens think is signed in.
//
// This is the one piece of static state left in the program, and the three portals ask it which
// screens to show, so the interesting cases are the empty session and the wrong role: every check
// has to answer false before anybody has signed in, otherwise a page opens for nobody.
//
// The session is process-wide, so each test signs out afterwards rather than relying on order.
@DisplayName("SessionManager - the account signed in for this run")
class SessionManagerTest {

    private static final User BUYER = new User("alice", "Alice Chan", "password1", UserRole.BUYER);
    private static final User SELLER = new User("charlie", "Charlie Lee", "password1", UserRole.SELLER);
    private static final User ADMIN = new User("admin", "Administrator", "admin123", UserRole.ADMIN);

    @AfterEach
    void signOut() {
        SessionManager.logout();
    }

    @Test
    @DisplayName("Before anybody signs in every check answers false")
    void emptySession_admitsNobody() {
        // Expected: the guards are asked before any page is built
        assertNull(SessionManager.getCurrentUser());
        assertFalse(SessionManager.isLoggedIn());
        assertFalse(SessionManager.isBuyer());
        assertFalse(SessionManager.isSeller());
        assertFalse(SessionManager.isAdmin());
    }

    @Test
    @DisplayName("A buyer session is a buyer session and nothing else")
    void buyerSession_isOnlyABuyer() {
        // Action
        SessionManager.login(BUYER);

        // Expected
        assertSame(BUYER, SessionManager.getCurrentUser(), "the session holds the account it was given");
        assertTrue(SessionManager.isLoggedIn());
        assertTrue(SessionManager.isBuyer());
        assertFalse(SessionManager.isSeller());
        assertFalse(SessionManager.isAdmin());
    }

    @Test
    @DisplayName("A seller session is a seller session and nothing else")
    void sellerSession_isOnlyASeller() {
        // Action
        SessionManager.login(SELLER);

        // Expected
        assertTrue(SessionManager.isLoggedIn());
        assertTrue(SessionManager.isSeller());
        assertFalse(SessionManager.isBuyer());
        assertFalse(SessionManager.isAdmin());
    }

    @Test
    @DisplayName("An administrator session is an administrator session and nothing else")
    void adminSession_isOnlyAnAdmin() {
        // Action
        SessionManager.login(ADMIN);

        // Expected
        assertTrue(SessionManager.isLoggedIn());
        assertTrue(SessionManager.isAdmin());
        assertFalse(SessionManager.isBuyer());
        assertFalse(SessionManager.isSeller());
    }

    @Test
    @DisplayName("Signing out clears the account, so the next run starts empty")
    void logout_clearsTheSession() {
        // Input
        SessionManager.login(BUYER);

        // Action
        SessionManager.logout();

        // Expected
        assertNull(SessionManager.getCurrentUser());
        assertFalse(SessionManager.isLoggedIn());
        assertFalse(SessionManager.isBuyer());
    }

    // --- the checkpoint of 2.2.3 ----------------------------------------------------------------

    @Test
    @DisplayName("Refreshing without an account source leaves the session as it is")
    void refresh_withoutASource_keepsTheSession() {
        SessionManager.login(ADMIN);

        assertTrue(SessionManager.refresh(null));
        assertSame(ADMIN, SessionManager.getCurrentUser());
    }

    @Test
    @DisplayName("Refreshing an empty session answers false and stays empty")
    void refresh_withoutASession_answersFalse() {
        assertFalse(SessionManager.refresh(name -> Optional.of(ADMIN)));
        assertNull(SessionManager.getCurrentUser());
    }

    @Test
    @DisplayName("Refreshing an account deactivated since it signed in ends the session (BR-25)")
    void refresh_signsOutAnAccountDeactivatedSinceSignIn() {
        SessionManager.login(ADMIN);
        User deactivated = new User("admin", "Administrator", "admin123", UserRole.ADMIN);
        deactivated.setActive(false);

        assertFalse(SessionManager.refresh(name -> Optional.of(deactivated)));
        assertNull(SessionManager.getCurrentUser());
    }

    @Test
    @DisplayName("Refreshing takes the stored row, so a name corrected meanwhile is picked up")
    void refresh_replacesTheHeldAccountWithTheStoredRow() {
        SessionManager.login(ADMIN);

        assertTrue(SessionManager.refresh(name -> Optional.of(
                new User("admin", "New Name", "admin123", UserRole.ADMIN))));
        assertEquals("New Name", SessionManager.getCurrentUser().getFullName());
    }
}
