package com.hkust.marketplace.controllers.seller;

import com.hkust.marketplace.models.ReferenceData;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.services.ServiceResult;
import com.hkust.marketplace.services.UserService;
import com.hkust.marketplace.utils.SceneManager;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;

/**
 * Controller for the seller registration screen.
 *
 * <p>The form collects the fields; the rules (BR-1, BR-2, BR-3) and the write are
 * {@code UserService.register}, which also hashes the password (BR-4), stores the preferred meet-up
 * point and the biography with the account, and sends it the welcome notification.
 */
public class SellerRegisterController {

    private final UserService userService;

    @FXML private TextField usernameField;
    @FXML private TextField fullNameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private ComboBox<String> meetupCombo;
    @FXML private TextArea bioArea;
    @FXML private Label errorLabel;
    @FXML private Label successLabel;

    /** Used by a loader without a controller factory; the screen then reports it is unconnected. */
    public SellerRegisterController() {
        this(null);
    }

    /**
     * @param userService the account rules; may be null only for the fallback above
     */
    public SellerRegisterController(UserService userService) {
        this.userService = userService;
    }

    @FXML
    public void initialize() {
        meetupCombo.setItems(FXCollections.observableArrayList(ReferenceData.HKUST_LOCATIONS));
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
                UserRole.SELLER,
                null,
                meetupCombo.getValue(),
                bioArea.getText());
        if (!result.isSuccess()) {
            showError(String.join(" ", result.getMessages()));
            return;
        }

        showSuccess("Seller account created! You can now login.");
        usernameField.clear();
        fullNameField.clear();
        passwordField.clear();
        confirmPasswordField.clear();
        meetupCombo.getSelectionModel().clearSelection();
        bioArea.clear();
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

    @FXML private void goLogin() { SceneManager.showSellerLogin(); }
    @FXML private void goWelcome() { SceneManager.showWelcome(); }
}
