package com.hkust.marketplace.ui;

import com.hkust.marketplace.models.ChatMessage;
import com.hkust.marketplace.models.ChatMessageKind;
import com.hkust.marketplace.models.ChatThread;
import com.hkust.marketplace.services.ChatService;
import com.hkust.marketplace.services.ServiceResult;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * The message list, search box and composer shared by the buyer and the seller.
 */
public final class ChatPane {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd MMM HH:mm");

    private ChatPane() {
    }

    /**
     * @param onMakeOffer called when the buyer sends a formal offer from this thread; null hides
     *                    that button
     */
    public static VBox create(ChatService chats, String actorUsername, ChatThread thread,
                              Runnable onMakeOffer) {
        VBox box = new VBox(8);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(12));

        Label heading = new Label("Chat");
        heading.getStyleClass().add("section-title");

        TextField search = new TextField();
        search.setPromptText("Search this chat");
        Button find = new Button("Search");
        find.getStyleClass().addAll("btn-outline", "btn-sm");
        HBox searchBar = new HBox(8, search, find);

        VBox messages = new VBox(6);
        Runnable reload = () -> show(messages, chats.search(actorUsername, thread.getId(), search.getText()));
        find.setOnAction(e -> reload.run());
        search.setOnAction(e -> reload.run());

        TextField input = new TextField();
        input.setPromptText("Write a message");
        HBox.setHgrow(input, Priority.ALWAYS);
        Button send = new Button("Send");
        send.getStyleClass().addAll("btn-primary", "btn-sm");
        send.setOnAction(e -> {
            ServiceResult result = chats.post(actorUsername, thread.getId(), input.getText(),
                    ChatMessageKind.TEXT);
            if (!result.isSuccess()) {
                messages.getChildren().add(note(String.join(" ", result.getMessages())));
                return;
            }
            input.clear();
            search.clear();
            reload.run();
        });
        HBox composer = new HBox(8, input, send);
        box.getChildren().addAll(heading, searchBar, messages, composer);
        if (onMakeOffer != null) {
            Button offer = new Button("Make offer");
            offer.getStyleClass().addAll("btn-outline", "btn-sm");
            offer.setOnAction(e -> onMakeOffer.run());
            box.getChildren().add(offer);
        }
        reload.run();
        return box;
    }

    private static void show(VBox messages, List<ChatMessage> lines) {
        messages.getChildren().clear();
        if (lines.isEmpty()) {
            messages.getChildren().add(note("No messages."));
            return;
        }
        for (ChatMessage line : lines) {
            String when = line.getSentAt() == null ? "" : line.getSentAt().format(TIME);
            String prefix = line.getKind() == ChatMessageKind.OFFER ? "Offer · " : "";
            Label text = new Label(prefix + "@" + line.getSenderUsername() + " · " + when
                    + "\n" + line.getBody());
            text.setWrapText(true);
            messages.getChildren().add(text);
        }
    }

    private static Label note(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #5a5a7a;");
        return label;
    }
}
