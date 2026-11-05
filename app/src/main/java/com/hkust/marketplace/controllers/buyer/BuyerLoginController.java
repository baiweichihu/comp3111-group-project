package com.hkust.marketplace.controllers.buyer;

import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.services.AuthService;
import com.hkust.marketplace.utils.SceneManager;
import com.hkust.marketplace.utils.SessionManager;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/**
 * Controller for the buyer sign-in screen.
 *
 * <p>The rules live in {@link AuthService}, which is shared with the seller and admin portals; this
 * class only turns the outcome into the message the screen shows.
 *
 * <p>Before the database was wired in, the check compared the stored hash against the typed text,
 * so no account could sign in. The check now goes through the service, which verifies the password
 * against the hash (BR-4) and, as A4 requires, reports an unknown username and a wrong password as
 * one outcome so the screen cannot be used to find out which usernames exist.
 */
public class BuyerLoginController {

    private final AuthService authService;

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    /** Used by a loader without a controller factory; the screen then reports it is unconnected. */
    public BuyerLoginController() {
        this(null);
    }

    /**
     * @param authService the shared sign-in rules; may be null only for the fallback above
     */
    public BuyerLoginController(AuthService authService) {
        this.authService = authService;
    }

    @FXML
    private void handleLogin() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        String username = usernameField.getText() == null ? "" : usernameField.getText().trim();
        String password = passwordField.getText() == null ? "" : passwordField.getText();

        if (authService == null) {
            showError("The database is not connected.");
            return;
        }

        AuthService.Result result = authService.authenticate(username, password, UserRole.BUYER);
        switch (result.getStatus()) {
            case EMPTY_INPUT -> showError("Please enter both username and password.");
            case INVALID_CREDENTIALS -> showError("Invalid username or password.");
            case WRONG_ROLE -> showError(
                    "This account is not a Buyer account. Please use the correct portal.");
            case INACTIVE_ACCOUNT -> showError("This account has been deactivated. Contact admin.");
            case SUCCESS -> {
                SessionManager.login(result.getUser());
                SceneManager.showBuyerDashboard();
            }
        }
    }

    private void showError(String msg) {
        errorLabel.setText(msg);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    @FXML
    private void goRegister() {
        SceneManager.showBuyerRegister();
    }

    @FXML
    private void goWelcome() {
        SceneManager.showWelcome();
    }
}
