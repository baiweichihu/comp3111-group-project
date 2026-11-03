package com.hkust.marketplace.ui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Optional;

/**
 * Shared modal dialogs that more than one screen needs.
 *
 * <p>The class exists because three admin flows have to collect a written reason under the same
 * rule (BR-19: non-empty after trimming, at most 500 characters): rejecting a submission
 * (UC-A1 step 4.1.5), taking a listing down (UC-A1 step 4.2.8.1) and hiding a review
 * (UC-A3 step 3.2.4). Writing that dialog three times would let the rule drift between screens,
 * so it lives here once.
 *
 * <p>Every method is static and the class cannot be instantiated. Nothing is stored on the
 * instance, so no state survives between calls.
 */
public final class DialogService {

    private DialogService() {
        // Utility class: no instances.
    }

    /**
     * Asks for a written reason and returns it trimmed.
     *
     * <p>The confirm button stays disabled while the trimmed text is empty and while it exceeds
     * {@code maxLength}, so an invalid reason can never be returned. The counter below the text
     * area shows how many characters have been typed, which is what BR-19 asks the administrator
     * to stay within.
     *
     * @param owner     window the dialog belongs to, so that it centres on the application; may be
     *                  {@code null} when no window is available yet
     * @param title     dialog title, shown in the window decoration
     * @param header    one line above the text area that names the subject of the decision
     * @param maxLength longest accepted reason, in characters; must be positive
     * @return the trimmed reason, or {@link Optional#empty()} when the administrator cancels
     * @throws IllegalArgumentException if {@code maxLength} is not positive
     */
    public static Optional<String> promptReason(Window owner, String title, String header, int maxLength) {
        if (maxLength <= 0) {
            throw new IllegalArgumentException("maxLength must be positive");
        }

        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        dialog.initOwner(owner);

        ButtonType confirm = new ButtonType("Confirm", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(confirm, cancel);

        TextArea area = new TextArea();
        area.setWrapText(true);
        area.setPrefRowCount(6);
        area.setPromptText("At most " + maxLength + " characters.");

        Label counter = new Label();
        counter.setStyle("-fx-font-size: 11px;");

        VBox body = new VBox(6, area, counter);
        body.setPadding(new Insets(8, 0, 0, 0));
        dialog.getDialogPane().setContent(body);
        dialog.getDialogPane().setPrefWidth(480);

        Node confirmButton = dialog.getDialogPane().lookupButton(confirm);

        Runnable refreshState = () -> {
            String text = area.getText() == null ? "" : area.getText().trim();
            boolean tooLong = text.length() > maxLength;
            boolean empty = text.isEmpty();
            counter.setText(text.length() + " / " + maxLength + (tooLong ? "  (too long)" : ""));
            counter.setTextFill(tooLong
                    ? javafx.scene.paint.Color.web("#c62828")
                    : javafx.scene.paint.Color.web("#9aa0b0"));
            confirmButton.setDisable(empty || tooLong);
        };
        area.textProperty().addListener((observable, oldText, newText) -> refreshState.run());
        refreshState.run();

        dialog.setResultConverter(button -> button == confirm
                ? (area.getText() == null ? "" : area.getText().trim())
                : null);

        return dialog.showAndWait();
    }
}
