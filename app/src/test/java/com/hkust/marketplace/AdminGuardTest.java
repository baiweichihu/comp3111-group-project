package com.hkust.marketplace;

import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.utils.AdminGuard;
import com.hkust.marketplace.utils.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// What these tests pin down (2.2.1, 2.2.3): who may run an administrator-only write.
//
// The identity the guard trusts is the session, never the username a write carries, so a caller
// who passes "admin" while signed out or while signed in as a buyer is refused. The account behind
// the session is re-read on every guarded call, so one deactivated or deleted while it is signed in
// is signed out at its next write (BR-25) instead of writing with a dead account.
//
// The guard takes the account lookup as a parameter, so these cases need no database: each passes
// the row it wants the guard to see.
@DisplayName("AdminGuard - who may run an administrator write")
class AdminGuardTest {

    private static final User ADMIN = new User("admin", "Administrator", "Admin123", UserRole.ADMIN);

    @AfterEach
    void signOut() {
        SessionManager.logout();
    }

    @Test
    @DisplayName("Nobody signed in is refused, whatever username the call carries")
    void denial_refusesAnEmptySession() {
        assertEquals(Optional.of(AdminGuard.NOT_ADMIN),
                AdminGuard.denial(name -> Optional.of(ADMIN)));
    }

    @Test
    @DisplayName("A buyer session is refused with the same sentence, so the role is not disclosed")
    void denial_refusesANonAdminSession() {
        User buyer = new User("alice", "Alice Chan", "password1", UserRole.BUYER);
        SessionManager.login(buyer);

        assertEquals(Optional.of(AdminGuard.NOT_ADMIN),
                AdminGuard.denial(name -> Optional.of(buyer)));
    }

    @Test
    @DisplayName("An administrator whose stored account is still active passes, and the row wins")
    void denial_admitsALiveAdministrator() {
        SessionManager.login(new User("admin", "Old Name", "Admin123", UserRole.ADMIN));

        assertTrue(AdminGuard.denial(name -> Optional.of(ADMIN)).isEmpty());
        assertEquals("Administrator", SessionManager.getCurrentUser().getFullName(),
                "the stored row replaces the copy the session held");
    }

    @Test
    @DisplayName("An administrator deactivated after signing in is signed out (BR-25)")
    void denial_endsTheSessionOfADeactivatedAccount() {
        SessionManager.login(ADMIN);
        User deactivated = new User("admin", "Administrator", "Admin123", UserRole.ADMIN);
        deactivated.setActive(false);

        assertEquals(Optional.of(AdminGuard.SESSION_ENDED),
                AdminGuard.denial(name -> Optional.of(deactivated)));
        assertNull(SessionManager.getCurrentUser(), "the session is cleared, not left standing");
    }

    @Test
    @DisplayName("An administrator whose account was deleted is signed out (BR-25)")
    void denial_endsTheSessionOfADeletedAccount() {
        SessionManager.login(ADMIN);

        assertEquals(Optional.of(AdminGuard.SESSION_ENDED),
                AdminGuard.denial(name -> Optional.empty()));
        assertNull(SessionManager.getCurrentUser());
    }
}
