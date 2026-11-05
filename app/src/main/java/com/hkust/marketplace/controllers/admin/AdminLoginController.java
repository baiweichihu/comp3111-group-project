package com.hkust.marketplace.controllers.admin;

import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.services.AuthService;
import com.hkust.marketplace.utils.SceneManager;
import com.hkust.marketplace.utils.SessionManager;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.util.Objects;

/**
 * Controller for the admin sign-in screen ({@code fxml/admin/AdminLoginView.fxml}).
 *
 * <p>The screen is sign-in only. Admins have no registration flow, so the single seeded account is
 * the only way an admin account exists (BR-18).
 *
 * <p>The rules live in {@link AuthService}; this class only turns the returned status into the
 * message the screen shows (3.1.6).
 *
 * <p>The service arrives through the constructor, which {@code AppContext.controller(Class)} calls
 * when the FXML loader builds this controller (9.6.1). The no-argument constructor is kept because
 * a loader without a controller factory falls back to it; it leaves the service null, and a sign-in
 * attempt then reports that the screen is not connected rather than throwing a
 * {@code NullPointerException} at the learner.
 */
public class AdminLoginController {

    private final AuthService authService;

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    /** Used by a loader that has no controller factory; see the class documentation. */
    public AdminLoginController() {
        this(null);
    }

    /**
     * @param authService the shared sign-in rules; may be null only for the fallback above
     */
    public AdminLoginController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Checks the credentials in the two fields and, on success, opens the admin dashboard.
     *
     * <p>Each status from {@link AuthService#authenticate} maps to one message. The order in which
     * the checks run is stated there, not here: an empty field first, an unknown account and a
     * wrong password as one outcome (A4), the role only after the password matched (A5), and the
     * account state last (A6).
     *
     * <p>Invoked by the button and by Enter in the password field; both point at this method so
     * that the two paths cannot diverge.
     */
    @FXML
    private void handleLogin() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        if (authService == null) {
            showError("The database is not connected.");
            return;
        }

        AuthService.Result result = authService.authenticate(
                usernameField.getText(), passwordField.getText(), UserRole.ADMIN);

        switch (result.getStatus()) {
            case EMPTY_INPUT -> showError("Please enter credentials.");
            case INVALID_CREDENTIALS -> showError("Invalid admin credentials.");
            case WRONG_ROLE -> showError("User is not admin.");
            case INACTIVE_ACCOUNT -> showError("Inactive account.");
            case SUCCESS -> {
                /* 3.1.6 Log in before switching scenes: the dashboard reads the session on load. */
                SessionManager.login(result.getUser());
                SceneManager.showAdminDashboard();
            }
        }
    }

    private void showError(String msg) {
        errorLabel.setText(Objects.requireNonNullElse(msg, ""));
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    @FXML private void goWelcome() { SceneManager.showWelcome(); }
}
