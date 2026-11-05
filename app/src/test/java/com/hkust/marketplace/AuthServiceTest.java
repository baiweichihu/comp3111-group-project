package com.hkust.marketplace;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.jdbc.JdbcUserRepository;
import com.hkust.marketplace.services.AuthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// What these tests pin down (Task 3.1, UC-C1 A4-A6, 9.6.3).
//
// AuthService is the one implementation of the sign-in rules, shared by the three portals. The
// order of the checks is the part that carries the security meaning, so each case below is a step
// of that order:
//   - an empty field is refused before any lookup;
//   - an unknown username and a wrong password are the same status, so the screen cannot be used
//     to find out which usernames exist (A4);
//   - the role is checked only after the password matched, so a stranger who types a seller's name
//     into the admin portal learns nothing (A5);
//   - the account state is checked last, so a deactivated account is only revealed to someone who
//     already knows the password (A6).
//
// Every test runs on an in-memory database of its own, so the accounts live in real rows and the
// hashes are the ones the User constructor produced (BR-4), not plaintext.
@DisplayName("AuthService - sign-in rules of the three portals")
class AuthServiceTest {

    private static final String ADMIN = "admin";
    private static final String SELLER = "charlie";
    private static final String PASSWORD = "Password1";

    private Database database;
    private AuthService auth;
    private JdbcUserRepository users;

    @BeforeEach
    void openDatabase() {
        database = TestDatabase.open();
        users = new JdbcUserRepository(database);
        users.insert(new User(ADMIN, "HKUST Marketplace Admin", PASSWORD, UserRole.ADMIN));
        users.insert(new User(SELLER, "Charlie Lee", PASSWORD, UserRole.SELLER));
        auth = new AuthService(users);
    }

    @AfterEach
    void closeDatabase() {
        database.close();
    }

    // --- the empty field comes first -------------------------------------------------------------

    @Test
    @DisplayName("A missing username is refused before any lookup")
    void authenticate_refusesMissingUsername() {
        // Input: the field is empty
        // Action
        AuthService.Result result = auth.authenticate("", PASSWORD, UserRole.ADMIN);

        // Expected: the status names the input, not the account
        assertEquals(AuthService.Status.EMPTY_INPUT, result.getStatus());
        assertNull(result.getUser());
    }

    @Test
    @DisplayName("A missing password is refused even when the username exists")
    void authenticate_refusesMissingPassword() {
        // Action
        AuthService.Result result = auth.authenticate(ADMIN, "", UserRole.ADMIN);

        // Expected
        assertEquals(AuthService.Status.EMPTY_INPUT, result.getStatus());
    }

    @Test
    @DisplayName("A null pair is refused rather than throwing")
    void authenticate_refusesNullFields() {
        // Action: both fields come from text fields and may be null
        AuthService.Result result = auth.authenticate(null, null, UserRole.ADMIN);

        // Expected
        assertEquals(AuthService.Status.EMPTY_INPUT, result.getStatus());
    }

    // --- A4: an unknown username and a wrong password share one outcome ---------------------------

    @Test
    @DisplayName("An unknown username and a wrong password give the same status (A4)")
    void authenticate_doesNotRevealWhetherTheUsernameExists() {
        // Action
        AuthService.Result unknown = auth.authenticate("nobody", PASSWORD, UserRole.ADMIN);
        AuthService.Result wrongPassword = auth.authenticate(ADMIN, "WrongPass1", UserRole.ADMIN);

        // Expected
        assertEquals(AuthService.Status.INVALID_CREDENTIALS, unknown.getStatus());
        assertEquals(unknown.getStatus(), wrongPassword.getStatus(),
                "telling the two apart would let the screen be used to enumerate usernames");
        assertNull(unknown.getUser());
        assertNull(wrongPassword.getUser());
    }

    // --- A5: the role is decided after the password ----------------------------------------

    @Test
    @DisplayName("The right password on the wrong portal is reported as a wrong role (A5)")
    void authenticate_reportsTheWrongRole() {
        // Input: a seller's credentials, typed into the admin portal
        // Action
        AuthService.Result result = auth.authenticate(SELLER, PASSWORD, UserRole.ADMIN);

        // Expected
        assertEquals(AuthService.Status.WRONG_ROLE, result.getStatus());
        assertNull(result.getUser(), "the account is not handed out to the wrong portal");
    }

    @Test
    @DisplayName("A wrong role is only revealed to someone who knows the password")
    void authenticate_hidesTheRoleBehindThePassword() {
        // Action: a seller's username with a wrong password, in the admin portal
        AuthService.Result result = auth.authenticate(SELLER, "WrongPass1", UserRole.ADMIN);

        // Expected: the role is not mentioned, because the password never matched
        assertEquals(AuthService.Status.INVALID_CREDENTIALS, result.getStatus());
    }

    // --- A6: the account state comes last --------------------------------------------------------

    @Test
    @DisplayName("A deactivated account with the right password is reported as inactive (A6)")
    void authenticate_reportsAnInactiveAccount() {
        // Input
        User admin = users.findByUsername(ADMIN).orElseThrow();
        admin.setActive(false);
        users.update(admin);

        // Action
        AuthService.Result result = auth.authenticate(ADMIN, PASSWORD, UserRole.ADMIN);

        // Expected
        assertEquals(AuthService.Status.INACTIVE_ACCOUNT, result.getStatus());
        assertNull(result.getUser());
    }

    @Test
    @DisplayName("A deactivated account with a wrong password reveals nothing (A6)")
    void authenticate_doesNotRevealTheAccountState() {
        // Input
        User admin = users.findByUsername(ADMIN).orElseThrow();
        admin.setActive(false);
        users.update(admin);

        // Action
        AuthService.Result result = auth.authenticate(ADMIN, "WrongPass1", UserRole.ADMIN);

        // Expected
        assertEquals(AuthService.Status.INVALID_CREDENTIALS, result.getStatus());
    }

    // --- the successful path ---------------------------------------------------------------------

    @Test
    @DisplayName("Correct credentials return the stored account, hash included")
    void authenticate_returnsTheStoredAccount() {
        // Action
        AuthService.Result result = auth.authenticate(ADMIN, PASSWORD, UserRole.ADMIN);

        // Expected: the account is the stored row, with the hash the reader needs later
        assertEquals(AuthService.Status.SUCCESS, result.getStatus());
        assertTrue(result.isSuccess());
        User user = result.getUser();
        assertNotNull(user);
        assertEquals(ADMIN, user.getUsername());
        assertEquals(UserRole.ADMIN, user.getRole());
        assertNotNull(user.getId(), "a stored account carries its identifier (9.3.12)");
        assertEquals(users.findByUsername(ADMIN).orElseThrow().getPasswordHash(), user.getPasswordHash(),
                "the returned account must carry the stored hash, not a rehashed value");
    }

    @Test
    @DisplayName("The username is trimmed and matched without regard to case")
    void authenticate_ignoresSpacingAndCase() {
        // Action
        AuthService.Result upper = auth.authenticate("ADMIN", PASSWORD, UserRole.ADMIN);
        AuthService.Result spaced = auth.authenticate("  admin  ", PASSWORD, UserRole.ADMIN);

        // Expected
        assertEquals(AuthService.Status.SUCCESS, upper.getStatus());
        assertEquals(AuthService.Status.SUCCESS, spaced.getStatus());
    }

    @Test
    @DisplayName("The same password signs the seller in to the seller portal")
    void authenticate_checksTheRolePerPortal() {
        // Action
        AuthService.Result seller = auth.authenticate(SELLER, PASSWORD, UserRole.SELLER);
        AuthService.Result buyer = auth.authenticate(SELLER, PASSWORD, UserRole.BUYER);

        // Expected
        assertEquals(AuthService.Status.SUCCESS, seller.getStatus());
        assertEquals(AuthService.Status.WRONG_ROLE, buyer.getStatus());
    }
}
