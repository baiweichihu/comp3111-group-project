package com.hkust.marketplace;

import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.services.AdminAuthService;
import com.hkust.marketplace.utils.DummyDataService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Unit tests for the admin sign-in rules (Task 3.1, UC-C1).
//
// What these tests pin down:
//   - the order of the checks, because the spec gives each failure its own message and the order
//     decides which message a user sees when two things are wrong at once;
//   - A4: an unknown username and a wrong password are indistinguishable from the outside;
//   - A5: a buyer or seller credential is reported separately;
//   - A6: a deactivated admin is rejected only after the password matched;
//   - the result carries the account on success and nothing otherwise.
//
// Fixtures: the seeded accounts are admin/admin123 (ADMIN), alice and bob (BUYER, password1),
// charlie and diana (SELLER, password1). The inactive-account cases deactivate the seeded admin
// and restore it in @AfterEach; DummyDataService has no removeUser yet (TODO 1.2.2), so adding a
// throwaway account would leave it behind for the whole run.
//
// Running:
//   cd app
//   .\mvnw.cmd test
@DisplayName("AdminAuthService - admin sign-in rules")
class AdminAuthServiceTest {

    private static final String ADMIN = "admin";
    private static final String ADMIN_PASSWORD = "admin123";
    private static final String BUYER = "alice";
    private static final String SELLER = "charlie";
    private static final String SAMPLE_PASSWORD = "password1";

    @AfterEach
    void restoreSeededAdmin() {
        User admin = DummyDataService.getInstance().findUser(ADMIN);
        if (admin != null) {
            admin.setActive(true);
        }
    }

    // --- success -------------------------------------------------------------------------------

    @Test
    @DisplayName("Seeded admin credentials sign in and return the account")
    void authenticate_acceptsSeededAdmin() {
        // Action
        AdminAuthService.Result result = AdminAuthService.authenticate(ADMIN, ADMIN_PASSWORD);

        // Expected
        assertEquals(AdminAuthService.Status.SUCCESS, result.getStatus());
        assertTrue(result.isSuccess());
        assertNotNull(result.getUser(), "a successful attempt must carry the account");
        assertEquals(ADMIN, result.getUser().getUsername());
        assertEquals(UserRole.ADMIN, result.getUser().getRole());
    }

    @Test
    @DisplayName("The username is trimmed and matched case-insensitively")
    void authenticate_normalisesTheUsername() {
        // Action
        AdminAuthService.Result padded = AdminAuthService.authenticate("  ADMIN  ", ADMIN_PASSWORD);
        AdminAuthService.Result mixedCase = AdminAuthService.authenticate("Admin", ADMIN_PASSWORD);

        // Expected
        assertEquals(AdminAuthService.Status.SUCCESS, padded.getStatus(), "surrounding spaces are ignored");
        assertEquals(AdminAuthService.Status.SUCCESS, mixedCase.getStatus(), "usernames are case insensitive");
    }

    @Test
    @DisplayName("The returned account is the stored one, not a copy")
    void authenticate_returnsTheStoredAccount() {
        // Action
        AdminAuthService.Result result = AdminAuthService.authenticate(ADMIN, ADMIN_PASSWORD);

        // Expected: the controller logs this exact object into the session.
        assertSame(DummyDataService.getInstance().findUser(ADMIN), result.getUser());
    }

    // --- A4: empty input -----------------------------------------------------------------------

    @Test
    @DisplayName("A missing username or password is rejected before any lookup")
    void authenticate_rejectsEmptyInput() {
        // Input
        String[] usernames = {null, "", "   "};
        String[] passwords = {null, ""};

        // Action + Expected
        for (String username : usernames) {
            assertEquals(AdminAuthService.Status.EMPTY_INPUT,
                    AdminAuthService.authenticate(username, ADMIN_PASSWORD).getStatus(),
                    "expected EMPTY_INPUT for username: [" + username + "]");
        }
        for (String password : passwords) {
            assertEquals(AdminAuthService.Status.EMPTY_INPUT,
                    AdminAuthService.authenticate(ADMIN, password).getStatus(),
                    "expected EMPTY_INPUT for password: [" + password + "]");
        }
    }

    // --- A4: unknown user and wrong password are indistinguishable ------------------------------

    @Test
    @DisplayName("An unknown username is reported as invalid credentials")
    void authenticate_rejectsUnknownUser() {
        // Action
        AdminAuthService.Result result = AdminAuthService.authenticate("nobody-here", ADMIN_PASSWORD);

        // Expected
        assertEquals(AdminAuthService.Status.INVALID_CREDENTIALS, result.getStatus());
        assertNull(result.getUser());
        assertFalse(result.isSuccess());
    }

    @Test
    @DisplayName("A wrong password is reported as the same status as an unknown username")
    void authenticate_rejectsWrongPassword() {
        // Action
        AdminAuthService.Result unknownUser = AdminAuthService.authenticate("nobody-here", ADMIN_PASSWORD);
        AdminAuthService.Result wrongPassword = AdminAuthService.authenticate(ADMIN, "not-the-password");

        // Expected: the two statuses must stay equal, otherwise the screen leaks which one failed.
        assertEquals(AdminAuthService.Status.INVALID_CREDENTIALS, wrongPassword.getStatus());
        assertEquals(unknownUser.getStatus(), wrongPassword.getStatus());
        assertNull(wrongPassword.getUser());
    }

    @Test
    @DisplayName("A password that is a prefix of the real one is still rejected")
    void authenticate_rejectsTruncatedPassword() {
        // Action
        AdminAuthService.Result result = AdminAuthService.authenticate(ADMIN, ADMIN_PASSWORD.substring(0, 4));

        // Expected
        assertEquals(AdminAuthService.Status.INVALID_CREDENTIALS, result.getStatus());
    }

    // --- A5: buyer and seller credentials ------------------------------------------------------

    @Test
    @DisplayName("Buyer and seller credentials are reported as the wrong role")
    void authenticate_rejectsOtherRoles() {
        // Action
        AdminAuthService.Result buyer = AdminAuthService.authenticate(BUYER, SAMPLE_PASSWORD);
        AdminAuthService.Result seller = AdminAuthService.authenticate(SELLER, SAMPLE_PASSWORD);

        // Expected
        assertEquals(AdminAuthService.Status.WRONG_ROLE, buyer.getStatus());
        assertEquals(AdminAuthService.Status.WRONG_ROLE, seller.getStatus());
        assertNull(buyer.getUser());
        assertNull(seller.getUser());
    }

    @Test
    @DisplayName("A buyer password that is wrong is reported as invalid credentials, not wrong role")
    void authenticate_checksThePasswordBeforeTheRole() {
        // Action
        AdminAuthService.Result result = AdminAuthService.authenticate(BUYER, "not-the-password");

        // Expected: the role is only revealed to somebody who knows the password.
        assertEquals(AdminAuthService.Status.INVALID_CREDENTIALS, result.getStatus());
    }

    // --- A6: deactivated accounts --------------------------------------------------------------

    @Test
    @DisplayName("A deactivated admin is rejected even with the right password")
    void authenticate_rejectsInactiveAdmin() {
        // Input
        User admin = DummyDataService.getInstance().findUser(ADMIN);
        admin.setActive(false);

        // Action
        AdminAuthService.Result result = AdminAuthService.authenticate(ADMIN, ADMIN_PASSWORD);

        // Expected
        assertEquals(AdminAuthService.Status.INACTIVE_ACCOUNT, result.getStatus());
        assertNull(result.getUser());

        // Cleanup happens in @AfterEach.
    }

    @Test
    @DisplayName("A deactivated admin with a wrong password is reported as invalid credentials")
    void authenticate_checksThePasswordBeforeTheAccountState() {
        // Input
        User admin = DummyDataService.getInstance().findUser(ADMIN);
        admin.setActive(false);

        // Action
        AdminAuthService.Result result = AdminAuthService.authenticate(ADMIN, "not-the-password");

        // Expected: the account state is not revealed without the password.
        assertEquals(AdminAuthService.Status.INVALID_CREDENTIALS, result.getStatus());
    }

    @Test
    @DisplayName("Re-activating the account makes it sign in again")
    void authenticate_acceptsAdminAfterReactivation() {
        // Input
        User admin = DummyDataService.getInstance().findUser(ADMIN);
        admin.setActive(false);
        assertEquals(AdminAuthService.Status.INACTIVE_ACCOUNT,
                AdminAuthService.authenticate(ADMIN, ADMIN_PASSWORD).getStatus());

        // Action
        admin.setActive(true);

        // Expected
        assertEquals(AdminAuthService.Status.SUCCESS,
                AdminAuthService.authenticate(ADMIN, ADMIN_PASSWORD).getStatus(),
                "BR-20: an account can be enabled again");
    }
}
