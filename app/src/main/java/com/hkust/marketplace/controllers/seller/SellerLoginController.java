package com.hkust.marketplace.controllers.seller;

import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.services.AuthService;
import com.hkust.marketplace.utils.SceneManager;
import com.hkust.marketplace.utils.SessionManager;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/**
 * Controller for the seller sign-in screen.
 *
 * <p>The rules live in {@link AuthService}, shared with the buyer and admin portals; this class
 * only turns the outcome into the message the screen shows. Before the database was wired in the
 * check compared the stored hash against the typed text, so no seller could sign in.
 *
 * <p>The two messages for an unknown account and a wrong password are one message here, as A4
 * requires: telling them apart would let the screen be used to find out which usernames exist.
 */
public class SellerLoginController {

    private final AuthService authService;

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    /** Used by a loader without a controller factory; the screen then reports it is unconnected. */
    public SellerLoginController() {
        this(null);
    }

    /**
     * @param authService the shared sign-in rules; may be null only for the fallback above
     */
    public SellerLoginController(AuthService authService) {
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

        AuthService.Result result = authService.authenticate(username, password, UserRole.SELLER);
        switch (result.getStatus()) {
            case EMPTY_INPUT -> showError("Please enter both username and password.");
            case INVALID_CREDENTIALS -> showError("Invalid username or password.");
            case WRONG_ROLE -> showError(
                    "This account is not a Seller account. Use the correct portal.");
            case INACTIVE_ACCOUNT -> showError("Account deactivated.");
            case SUCCESS -> {
                SessionManager.login(result.getUser());
                SceneManager.showSellerDashboard();
            }
        }
    }

    private void showError(String msg) {
        errorLabel.setText(msg);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    @FXML private void goRegister() { SceneManager.showSellerRegister(); }
    @FXML private void goWelcome() { SceneManager.showWelcome(); }
}
