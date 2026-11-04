package com.hkust.marketplace.controllers.admin;

import com.hkust.marketplace.services.AdminAuthService;
import com.hkust.marketplace.services.AuthService;
import com.hkust.marketplace.utils.SceneManager;
import com.hkust.marketplace.utils.SessionManager;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/**
 * Controller for the admin sign-in screen ({@code fxml/admin/AdminLoginView.fxml}).
 *
 * <p>The screen is sign-in only. Admins have no registration flow, so the single seeded account is
 * the only way an admin account exists (BR-18).
 *
 * <p>The rules live in {@link AdminAuthService}; this class only turns the returned status into
 * the message the screen shows.
 */
public class AdminLoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    /**
     * Checks the credentials in the two fields and, on success, opens the admin dashboard.
     *
     * <p>Each status from {@link AdminAuthService#authenticate(String, String)} maps to one
     * message; the order in which the cases are decided is documented on that method.
     *
     * <p>Invoked by the button and by Enter in the password field; both point at this method so
     * that the two paths cannot diverge.
     */
    @FXML
    private void handleLogin() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        AuthService.Result result =
                AdminAuthService.authenticate(usernameField.getText(), passwordField.getText());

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
        errorLabel.setText(msg);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    @FXML private void goWelcome() { SceneManager.showWelcome(); }
}
