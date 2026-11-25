package com.hkust.marketplace.ui;

import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Every modal the screens need, so that no controller builds an {@code Alert} or a confirmation
 * dialog of its own (2.3.3).
 *
 * <p>Three reasons the class exists: the written reason of BR-19 is collected identically on three
 * screens, the deletion confirmations of BR-24 and BR-27 print the same two lists, and a
 * confirmation that a stray click can answer is worded in one place.
 *
 * <p>Every method is static and the class cannot be instantiated, so nothing is stored between
 * calls. A caller hands in the window the dialog belongs to; a {@code null} owner is accepted and
 * the dialog centres on the screen instead, which is what a page still being built has to do.
 */
public final class DialogService {

    /* Secondary text inside a dialog body: smaller and grey against the bold heading above it. */
    private static final String META_STYLE = "-fx-text-fill: #5a5a7a; -fx-font-size: 12px;";

    /* 2.3.3 One size for every body, so that a statement, a refusal and the typed confirmation of a
     * deletion all open at the same width and height instead of resizing with their text. The text
     * wraps at the width, and scrolls when it is taller than the box (see scrollable). */
    private static final double BODY_WIDTH = 460;
    private static final double BODY_HEIGHT = 400;

    /* 2.3.3 Room between the text and the box it sits in, left and right as well as above and below;
     * without it the first and last characters touch the edge of the dialog. */
    private static final Insets BODY_PADDING = new Insets(12, 16, 12, 16);

    private DialogService() {
        // Utility class: no instances.
    }

    /**
     * Shows a statement the user only has to read (2.3.3).
     *
     * <p>Used where the program has something to say and nothing to ask, such as the outcome of a
     * decision that has already been stored.
     *
     * @param owner   window the dialog belongs to, may be {@code null}
     * @param title   window title, may be {@code null} to keep the platform default
     * @param header  the line above the text, may be {@code null}
     * @param message the text itself, never {@code null}
     */
    public static void inform(Window owner, String title, String header, String message) {
        show(Alert.AlertType.INFORMATION, owner, title, header, message);
    }

    /**
     * Shows a refusal the user has to read before trying something else (2.3.3).
     *
     * <p>Used when a rule says no: a record is in the wrong state, a confirmation does not match, or
     * an action is no longer available.
     *
     * @param owner   window the dialog belongs to, may be {@code null}
     * @param title   window title, may be {@code null} to keep the platform default
     * @param header  the line above the text, may be {@code null}
     * @param message what was refused and why, never {@code null}
     */
    public static void warn(Window owner, String title, String header, String message) {
        show(Alert.AlertType.WARNING, owner, title, header, message);
    }

    /**
     * Shows a failure of the program or of the file system, as opposed to a refused rule (2.3.3).
     *
     * <p>A refused rule is a {@link #warn}, because the user could have acted differently; this one
     * means the program could not do what it was asked, such as writing the exported file.
     *
     * @param owner   window the dialog belongs to, may be {@code null}
     * @param title   window title, may be {@code null} to keep the platform default
     * @param header  the line above the text, may be {@code null}
     * @param message what failed and, where it is known, why, never {@code null}
     */
    public static void error(Window owner, String title, String header, String message) {
        show(Alert.AlertType.ERROR, owner, title, header, message);
    }

    /**
     * Asks the user to confirm an action and returns what they chose.
     *
     * <p>The dialog carries two buttons only, OK and Cancel, and closing it counts as Cancel. A
     * caller therefore writes {@code if (!DialogService.confirm(...)) return;} and nothing is
     * stored on that path.
     *
     * @param owner   window the dialog belongs to, so that it centres on the application; may be
     *                {@code null} when no window is available yet
     * @param header  the question, shown above the text
     * @param message what the confirmation commits the user to; may be empty but not {@code null}
     * @return {@code true} when OK was pressed, {@code false} on Cancel or on a closed window
     */
    public static boolean confirm(Window owner, String header, String message) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText(header);
        confirm.initOwner(owner);
        Optional<ButtonType> answer = confirm.showAndWait();
        return answer.isPresent() && answer.get() == ButtonType.OK;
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

    /**
     * Asks for a record name to be typed exactly, then runs the deletion the caller supplies.
     *
     * <p>The dialog prints what the deletion removes and what it keeps, which is what BR-24 and
     * BR-27 ask the administrator to see before deciding. A name that does not match the record
     * exactly (case included) clears the field, says what is wrong and keeps the dialog open, so
     * the confirmation is retried in place rather than started over. A refusal from the caller is
     * printed in the same place and also keeps the dialog open, because it can be caused by data
     * that changed while this dialog was on screen.
     *
     * @param owner       window the dialog belongs to; may be {@code null}
     * @param title       dialog title, shown in the window decoration
     * @param header      the question, shown above the body
     * @param deleted     what the deletion removes, one line each
     * @param kept        what the deletion keeps, one line each
     * @param expectedText the exact name that has to be typed; also used as the field prompt
     * @param mismatch    what to say when the typed name differs
     * @param action      runs the deletion with the typed name; returns the refusal to print, or
     *                    {@link Optional#empty()} once the record is gone
     * @return {@code true} when the deletion ran to completion, {@code false} on Cancel or when the
     *         user gave up after a refusal
     * @throws IllegalArgumentException if {@code expectedText} is null or blank
     */
    public static boolean confirmDeletion(Window owner,
                                          String title,
                                          String header,
                                          List<String> deleted,
                                          List<String> kept,
                                          String expectedText,
                                          String mismatch,
                                          Function<String, Optional<String>> action) {
        if (expectedText == null || expectedText.isBlank()) {
            throw new IllegalArgumentException("expectedText must name the record");
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        dialog.initOwner(owner);

        Label warning = new Label("This cannot be undone.");
        warning.setStyle("-fx-text-fill: #c62828; -fx-font-weight: bold;");
        warning.setWrapText(true);

        Label instruction = new Label("Type " + expectedText + " to confirm.");
        instruction.setStyle(META_STYLE);
        instruction.setWrapText(true);
        TextField confirmField = new TextField();
        confirmField.setPromptText(expectedText);

        Label error = new Label();
        error.setStyle("-fx-text-fill: #c62828;");
        error.setWrapText(true);

        VBox body = new VBox(10, warning, summaryBlock("Will be deleted", deleted),
                summaryBlock("Will be kept", kept), instruction, confirmField, error);
        body.setPadding(BODY_PADDING);
        dialog.getDialogPane().setContent(scrollable(body));

        ButtonType delete = new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(delete, cancel);

        boolean[] done = {false};
        dialog.getDialogPane().lookupButton(delete).addEventFilter(ActionEvent.ACTION, event -> {
            String typed = confirmField.getText() == null ? "" : confirmField.getText().trim();
            if (!typed.equals(expectedText)) {
                error.setText(mismatch);
                confirmField.clear();
                event.consume();
                return;
            }
            Optional<String> refusal = action.apply(typed);
            if (refusal.isPresent()) {
                error.setText(refusal.get());
                event.consume();
                return;
            }
            done[0] = true;
        });

        dialog.showAndWait();
        return done[0];
    }

    private static void show(Alert.AlertType type, Window owner, String title, String header, String message) {
        Alert alert = new Alert(type, "", ButtonType.OK);
        if (title != null && !title.isBlank()) {
            alert.setTitle(title);
        }
        alert.setHeaderText(header);
        alert.initOwner(owner);
        /* 2.3.3 The icon, the header and the button stay the platform's; only the body is ours, so
         * that a refusal listing several records wraps at a known width and scrolls when it is
         * taller than BODY_MAX_HEIGHT instead of being cut off. */
        alert.getDialogPane().setContent(scrollable(messageBlock(message)));
        alert.showAndWait();
    }

    /* 2.3.3 A body of one fixed size: the text wraps at BODY_WIDTH and scrolls once it is taller
     * than BODY_HEIGHT, so the dialog opens at the same size whatever it holds and the button bar
     * never leaves the screen. */
    private static ScrollPane scrollable(Node content) {
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefSize(BODY_WIDTH, BODY_HEIGHT);
        scroll.setMinSize(BODY_WIDTH, BODY_HEIGHT);
        scroll.setMaxSize(BODY_WIDTH, BODY_HEIGHT);
        scroll.setStyle("-fx-background-color: transparent; -fx-background-insets: 0; -fx-padding: 0;");
        return scroll;
    }

    private static VBox messageBlock(String message) {
        Label text = new Label(message);
        text.setWrapText(true);
        VBox box = new VBox(text);
        box.setPadding(BODY_PADDING);
        return box;
    }

    /* The two labelled bullet lists a deletion confirmation prints. */
    private static VBox summaryBlock(String heading, List<String> lines) {
        VBox box = new VBox(3);
        Label title = new Label(heading);
        title.setStyle("-fx-font-weight: bold;");
        box.getChildren().add(title);
        for (String line : lines) {
            Label item = new Label("- " + line);
            item.setStyle(META_STYLE);
            item.setWrapText(true);
            box.getChildren().add(item);
        }
        return box;
    }
}
