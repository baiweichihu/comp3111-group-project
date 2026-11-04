package com.hkust.marketplace.services;

import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.utils.DummyDataService;

import java.util.Optional;

/**
 * The admin portal's entry point to the sign-in rules (9.5.3, Task 3.1, UC-C1).
 *
 * <p>Thin on purpose: it fixes the expected role to {@link UserRole#ADMIN} and hands everything
 * else to {@link AuthService}, so the order of the checks and the meaning of each outcome are
 * stated once for all three portals.
 *
 * <p><strong>Interim shape.</strong> The method stays static and still reads the in-memory store
 * because {@code AdminLoginController} is a JavaFX controller that nothing can inject into yet:
 * the controller factory of 9.6.1 does not exist in this round, so the screen has no way to
 * receive a service. 9.6.3 replaces the call site with a {@link AuthService} field, and 9.6.5
 * removes the in-memory store this class currently reads.
 */
public final class AdminAuthService {

    /*
     * 9.6.3 The account source below is the only reference the service layer has to the in-memory
     * store, and it exists for the reason given in the class documentation. AuthService itself
     * knows only AccountLookup, so replacing this line is the whole of the change.
     */
    private static final AuthService AUTH = new AuthService(
            name -> Optional.ofNullable(DummyDataService.getInstance().findUser(name)));

    private AdminAuthService() {
        // Utility class: no instances.
    }

    /**
     * Checks one pair of credentials, expecting an administrator.
     *
     * @param username the username as typed, may be null
     * @param password the raw password as typed, may be null
     * @return the outcome of {@link AuthService#authenticate(String, String, UserRole)}; never null
     */
    public static AuthService.Result authenticate(String username, String password) {
        return AUTH.authenticate(username, password, UserRole.ADMIN);
    }
}
