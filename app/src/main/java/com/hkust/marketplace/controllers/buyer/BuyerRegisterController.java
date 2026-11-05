package com.hkust.marketplace.controllers.buyer;

import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.services.ServiceResult;
import com.hkust.marketplace.services.UserService;
import com.hkust.marketplace.utils.SceneManager;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;

/**
 * Controller for the buyer registration screen.
 *
 * <p>The form collects the fields; the rules (BR-1, BR-2, BR-3) and the write are
 * {@code UserService.register}, which also hashes the password (BR-4) and sends the account its
 * welcome notification. This class decides nothing about what a valid account is.
 */
public class BuyerRegisterController {

    private final UserService userService;

    @FXML private TextField usernameField;
    @FXML private TextField fullNameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private ComboBox<String> residenceCombo;
    @FXML private Label errorLabel;
    @FXML private Label successLabel;

    /** Used by a loader without a controller factory; the screen then reports it is unconnected. */
    public BuyerRegisterController() {
        this(null);
    }

    /**
     * @param userService the account rules; may be null only for the fallback above
     */
    public BuyerRegisterController(UserService userService) {
        this.userService = userService;
    }

    @FXML
    public void initialize() {
        residenceCombo.setItems(FXCollections.observableArrayList(
                "Hall 1", "Hall 2", "Hall 3", "Hall 4", "Hall 5",
                "Hall 6", "Hall 7", "Hall 8", "Hall 9",
                "UG Hall 1", "UG Hall 2", "Off-campus"
        ));
    }

    @FXML
    private void handleRegister() {
        hideMessages();

        if (userService == null) {
            showError("The database is not connected.");
            return;
        }

        ServiceResult result = userService.register(
                usernameField.getText(),
                fullNameField.getText(),
                passwordField.getText(),
                confirmPasswordField.getText(),
                UserRole.BUYER,
                residenceCombo.getValue(),
                null,
                null);
        if (!result.isSuccess()) {
            showError(String.join(" ", result.getMessages()));
            return;
        }

        showSuccess("Registration successful! You can now login.");
        usernameField.clear();
        fullNameField.clear();
        passwordField.clear();
        confirmPasswordField.clear();
        residenceCombo.getSelectionModel().clearSelection();
    }

    private void showError(String msg) {
        errorLabel.setText(msg);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void showSuccess(String msg) {
        successLabel.setText(msg);
        successLabel.setVisible(true);
        successLabel.setManaged(true);
    }

    private void hideMessages() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
        successLabel.setVisible(false);
        successLabel.setManaged(false);
    }

    @FXML private void goLogin() { SceneManager.showBuyerLogin(); }
    @FXML private void goWelcome() { SceneManager.showWelcome(); }
}
