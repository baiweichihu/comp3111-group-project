package com.hkust.marketplace.controllers.seller;

import com.hkust.marketplace.models.*;
import com.hkust.marketplace.services.ChatService;
import com.hkust.marketplace.services.ListingService;
import com.hkust.marketplace.services.NotificationService;
import com.hkust.marketplace.services.PhotoStore;
import com.hkust.marketplace.services.ReviewService;
import com.hkust.marketplace.services.ServiceResult;
import com.hkust.marketplace.services.TradeService;
import com.hkust.marketplace.services.UserService;
import com.hkust.marketplace.ui.ChatPane;
import com.hkust.marketplace.utils.SceneManager;
import com.hkust.marketplace.utils.SessionManager;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Controller for the seller's dashboard.
 *
 * <p>Reads and writes through the services it is given (9.6.6): my listings, the submission form,
 * the statistics page, the ratings received and the notification board. The submission rules stay
 * in {@code ListingService.submitForReview}, so this screen only reports what came back.
 */
public class SellerDashboardController {

    private final ListingService listingService;
    private final ReviewService reviewService;
    private final NotificationService notificationService;
    private final UserService userService;
    private final TradeService tradeService;
    private final ChatService chatService;

    @FXML private StackPane contentPane;
    @FXML private Label pageTitle;
    @FXML private Label welcomeLabel;
    @FXML private Button btnListings, btnCreate, btnRequests, btnStats, btnReviews, btnNotifications, btnProfile;

    private Button currentActiveBtn;
    private Label unreadNotificationBadge;
    private String myListingsSort = "Newest";

    /** Used by a loader without a controller factory; the screen then says it is not connected. */
    public SellerDashboardController() {
        this(null, null, null, null, null, null);
    }

    /**
     * @param listingService      the seller's own listings and their submission rules
     * @param reviewService       the ratings this seller received
     * @param notificationService the seller's own board
     */
    public SellerDashboardController(ListingService listingService, ReviewService reviewService,
                                     NotificationService notificationService) {
        this(listingService, reviewService, notificationService, null, null, null);
    }

    /**
     * @param listingService      the seller's own listings and their submission rules
     * @param reviewService       the ratings this seller received
     * @param notificationService the seller's own board
     * @param userService         the seller's own account and profile rules
     */
    public SellerDashboardController(ListingService listingService, ReviewService reviewService,
                                     NotificationService notificationService, UserService userService) {
        this(listingService, reviewService, notificationService, userService, null, null);
    }

    public SellerDashboardController(ListingService listingService, ReviewService reviewService,
                                     NotificationService notificationService, UserService userService,
                                     TradeService tradeService, ChatService chatService) {
        this.listingService = listingService;
        this.reviewService = reviewService;
        this.notificationService = notificationService;
        this.userService = userService;
        this.tradeService = tradeService;
        this.chatService = chatService;
    }

    @FXML
    public void initialize() {
        User user = SessionManager.getCurrentUser();
        if (user != null) welcomeLabel.setText("Hello, " + user.getFullName());
        unreadNotificationBadge = new Label();
        unreadNotificationBadge.setStyle("-fx-background-color: #e53935; -fx-text-fill: white;"
                + "-fx-font-size: 10px; -fx-font-weight: bold; -fx-background-radius: 999;"
                + "-fx-padding: 2 6 2 6; -fx-min-width: 20; -fx-alignment: center;");
        unreadNotificationBadge.setVisible(false);
        unreadNotificationBadge.setManaged(false);
        btnNotifications.setGraphic(unreadNotificationBadge);
        btnNotifications.setContentDisplay(ContentDisplay.RIGHT);
        btnNotifications.setGraphicTextGap(8);
        refreshNotificationBadge();
        currentActiveBtn = btnListings;
        if (listingService == null) {
            contentPane.getChildren().setAll(new Label(
                    "The database is not connected. Restart the application."));
            return;
        }
        showMyListings();
    }

    private void setActive(Button btn, String title) {
        if (currentActiveBtn != null) currentActiveBtn.getStyleClass().remove("sidebar-btn-active");
        btn.getStyleClass().add("sidebar-btn-active");
        currentActiveBtn = btn;
        pageTitle.setText(title);
        refreshNotificationBadge();
    }

    @FXML
    private void showMyListings() {
        setActive(btnListings, "My Listings");
        contentPane.getChildren().clear();

        VBox root = new VBox(14);
        root.setPadding(new Insets(4));

        User user = SessionManager.getCurrentUser();
        List<Listing> myListings = user == null
                ? List.of()
                : new ArrayList<>(listingService.listingsOf(user.getId()));
        ComboBox<String> sort = new ComboBox<>(FXCollections.observableArrayList(
                "Newest", "Price: low to high", "Price: high to low"));
        sort.setValue(myListingsSort);
        VBox listingRows = new VBox(14);
        Runnable refreshListings = () -> {
            List<Listing> sortedListings = new ArrayList<>(myListings);
            if ("Price: low to high".equals(sort.getValue())) {
                sortedListings.sort(Comparator.comparing(
                        SellerDashboardController::listingSortPrice,
                        Comparator.nullsLast(Comparator.naturalOrder())));
            } else if ("Price: high to low".equals(sort.getValue())) {
                sortedListings.sort(Comparator.comparing(
                        SellerDashboardController::listingSortPrice,
                        Comparator.nullsLast(Comparator.reverseOrder())));
            } else {
                sortedListings.sort(Comparator.comparing(
                        Listing::getPostedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())));
            }
            listingRows.getChildren().clear();
            if (sortedListings.isEmpty()) {
                Label empty = new Label("You have not posted any listings yet.");
                empty.setStyle("-fx-text-fill: #5a5a7a;");
                listingRows.getChildren().add(empty);
            } else {
                for (Listing listing : sortedListings) {
                    listingRows.getChildren().add(createListingRow(listing));
                }
            }
        };
        sort.setOnAction(event -> {
            myListingsSort = sort.getValue();
            refreshListings.run();
        });
        root.getChildren().addAll(new HBox(10, new Label("Sort"), sort), listingRows);
        refreshListings.run();
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    private static Double listingSortPrice(Listing listing) {
        return listing.getType() == ListingType.SELL ? listing.getPrice() : null;
    }

    @FXML
    private void showRequests() {
        showRequests(null);
    }

    private void showRequests(String listingId) {
        setActive(btnRequests, "Offers & Requests");
        contentPane.getChildren().clear();

        User user = SessionManager.getCurrentUser();
        if (tradeService == null || user == null) {
            contentPane.getChildren().add(new Label("Offer management is not connected."));
            return;
        }

        List<Offer> requests = new ArrayList<>();
        for (Offer offer : tradeService.offersReceivedBySeller(user.getId())) {
            if ((offer.getStatus().isOpen() || offer.getStatus() == OfferStatus.ACCEPTED)
                    && (listingId == null || listingId.equals(offer.getListingId()))) {
                requests.add(offer);
            }
        }
        VBox root = new VBox(12);
        root.setPadding(new Insets(4));
        if (requests.isEmpty()) {
            root.getChildren().add(new Label(listingId == null
                    ? "No offers, requests, or accepted deals."
                    : "No offers or requests for this listing."));
        } else {
            for (Offer offer : requests) {
                root.getChildren().add(requestCard(offer, user));
            }
        }
        contentPane.getChildren().add(new ScrollPane(root));
    }

    private void showListingDetails(String listingId) {
        User user = SessionManager.getCurrentUser();
        Optional<Listing> found = listingService == null ? Optional.empty() : listingService.find(listingId);
        if (user == null || found.isEmpty() || !user.getId().equals(found.get().getSellerId())) {
            new Alert(Alert.AlertType.WARNING, "This listing is no longer available.").showAndWait();
            showMyListings();
            return;
        }

        Listing listing = found.get();
        setActive(btnListings, "My Listings");
        VBox page = new VBox(12);
        page.setPadding(new Insets(4));
        Button back = new Button("Back to My Listings");
        back.getStyleClass().addAll("btn-outline", "btn-sm");
        back.setOnAction(event -> showMyListings());
        Label title = new Label(listing.getTitle());
        title.getStyleClass().add("section-title");
        Label summary = new Label(listing.getCategory() + " · " + listing.getTypeDisplay()
                + " · " + listing.getCondition() + " · " + listing.getStatusDisplay());
        summary.setStyle("-fx-text-fill: #5a5a7a;");
        Label description = new Label(listing.getDescription() == null
                ? "" : listing.getDescription());
        description.setWrapText(true);
        Label price = new Label(listing.getPriceDisplay());
        Label meetup = new Label("Meet-up location: " + listing.getMeetupLocation());
        page.getChildren().addAll(back, title, summary, description, price, meetup);
        contentPane.getChildren().setAll(new ScrollPane(page));
    }

    private HBox requestCard(Offer offer, User seller) {
        HBox card = new HBox(12);
        card.getStyleClass().add("card");
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(12));

        Label heading = new Label(offer.getListingTitle());
        heading.setStyle("-fx-font-weight: bold;");
        Label summary = new Label(requestSummary(offer) + " · " + requestStatus(offer));
        summary.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 12px;");
        VBox info = new VBox(2, heading, summary);
        HBox.setHgrow(info, Priority.ALWAYS);

        HBox actions = new HBox(8);

        Button details = new Button("Details");
        details.getStyleClass().addAll("btn-outline", "btn-sm");
        details.setOnAction(event -> showRequestDetails(offer));
        Button chat = new Button("Open Chat");
        chat.getStyleClass().addAll("btn-outline", "btn-sm");
        chat.setOnAction(event -> openRequestChat(offer, seller));
        actions.getChildren().addAll(details, chat);

        if (offer.getStatus().isOpen()) {
            Button decline = new Button("Decline");
            decline.getStyleClass().addAll("btn-outline", "btn-sm");
            decline.setOnAction(event -> answerRequest(offer, seller, false));
            actions.getChildren().add(decline);
        }
        if (offer.getStatus() == OfferStatus.PENDING) {
            Button accept = new Button("Accept");
            accept.getStyleClass().addAll("btn-outline", "btn-sm");
            accept.setOnAction(event -> answerRequest(offer, seller, true));
            actions.getChildren().add(accept);
        }
        if (offer.getStatus() == OfferStatus.PENDING && offer.getKind() != ListingType.GIVEAWAY) {
            Button counter = new Button("Counter");
            counter.getStyleClass().addAll("btn-outline", "btn-sm");
            counter.setOnAction(event -> counterRequest(offer, seller));
            actions.getChildren().add(counter);
        }

        card.getChildren().addAll(info, actions);
        return card;
    }

    private static String requestStatus(Offer offer) {
        if (offer.getStatus() == OfferStatus.ACCEPTED) {
            return "In Progress";
        }
        if (offer.getStatus() == OfferStatus.COUNTERED) {
            return "Countered · waiting for buyer";
        }
        return offer.getStatus().getLabel();
    }

    private String requestSummary(Offer offer) {
        String kind = offer.getKind() == null ? "Request" : offer.getKind().getLabel() + " request";
        String value;
        if (offer.getKind() == ListingType.SELL) {
            value = offer.getPrice() == null ? "Price not provided" : String.format("HK$ %.2f", offer.getPrice());
        } else if (offer.getKind() == ListingType.LEND) {
            value = "Borrow: " + formatDateTime(offer.getBorrowStartAt())
                    + " to " + formatDateTime(offer.getBorrowEndAt());
        } else {
            value = "Giveaway claim";
        }
        return kind + " from @" + offer.getBuyerUsername() + " · " + value;
    }

    private void showRequestDetails(Offer offer) {
        String details = "Listing: " + offer.getListingTitle()
                + "\nBuyer: @" + offer.getBuyerUsername()
                + "\nRequest type: " + (offer.getKind() == null ? "Unknown" : offer.getKind().getLabel())
                + "\nStatus: " + offer.getStatus().getLabel()
                + "\nSubmitted: " + formatDateTime(offer.getCreatedAt());
        if (offer.getKind() == ListingType.SELL) {
            details += "\nOffered price: "
                    + (offer.getPrice() == null ? "Not provided" : String.format("HK$ %.2f", offer.getPrice()));
        } else if (offer.getKind() == ListingType.LEND) {
            details += "\nBorrow starts: " + formatDateTime(offer.getBorrowStartAt())
                    + "\nBorrow ends: " + formatDateTime(offer.getBorrowEndAt());
        }
        Alert dialog = new Alert(Alert.AlertType.INFORMATION, details, ButtonType.OK);
        dialog.setTitle("Request Details");
        dialog.setHeaderText(offer.getListingTitle());
        dialog.showAndWait();
    }

    private void answerRequest(Offer offer, User seller, boolean accept) {
        String action = accept ? "accept" : "decline";
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "Are you sure you want to " + action + " this request?",
                ButtonType.YES, ButtonType.NO);
        confirmation.setTitle("Confirm Request");
        confirmation.setHeaderText(offer.getListingTitle());
        if (confirmation.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) {
            return;
        }
        ServiceResult result = accept
                ? tradeService.accept(seller.getUsername(), offer.getId())
                : tradeService.decline(seller.getUsername(), offer.getId());
        if (!result.isSuccess()) {
            showRequestFailure(result);
            return;
        }
        new Alert(Alert.AlertType.INFORMATION,
                accept ? "Request accepted." : "Request declined.").showAndWait();
        showRequests();
    }

    private void counterRequest(Offer offer, User seller) {
        Double counterPrice = null;
        LocalDateTime counterEnd = null;
        if (offer.getKind() == ListingType.SELL) {
            TextInputDialog dialog = new TextInputDialog(
                    offer.getPrice() == null ? "" : Double.toString(offer.getPrice()));
            dialog.setTitle("Counter Offer");
            dialog.setHeaderText(offer.getListingTitle());
            dialog.setContentText("Counter price (HK$):");
            Optional<String> value = dialog.showAndWait();
            if (value.isEmpty()) {
                return;
            }
            try {
                counterPrice = Double.parseDouble(value.get().trim());
                if (!Double.isFinite(counterPrice)) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException invalidPrice) {
                new Alert(Alert.AlertType.WARNING, "Enter a valid counter price.").showAndWait();
                return;
            }
        } else if (offer.getKind() == ListingType.LEND) {
            DateTimeFormatter format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            TextInputDialog dialog = new TextInputDialog(
                    offer.getBorrowEndAt() == null ? "" : offer.getBorrowEndAt().format(format));
            dialog.setTitle("Counter Borrow Request");
            dialog.setHeaderText(offer.getListingTitle());
            dialog.setContentText("New end time (yyyy-MM-dd HH:mm):");
            Optional<String> value = dialog.showAndWait();
            if (value.isEmpty()) {
                return;
            }
            try {
                counterEnd = LocalDateTime.parse(value.get().trim(), format);
            } catch (DateTimeParseException invalidDate) {
                new Alert(Alert.AlertType.WARNING,
                        "Enter the end time as yyyy-MM-dd HH:mm.").showAndWait();
                return;
            }
        } else {
            return;
        }

        ServiceResult result = tradeService.counter(
                seller.getUsername(), offer.getId(), counterPrice, counterEnd);
        if (!result.isSuccess()) {
            showRequestFailure(result);
            return;
        }
        new Alert(Alert.AlertType.INFORMATION, "Counter sent to the buyer.").showAndWait();
        showRequests();
    }

    private void openRequestChat(Offer offer, User seller) {
        if (chatService == null) {
            new Alert(Alert.AlertType.WARNING, "Chat is not connected.").showAndWait();
            return;
        }
        ServiceResult opened = chatService.openForSeller(
                seller.getUsername(), offer.getListingId(), offer.getBuyerUsername());
        if (!opened.isSuccess()) {
            showRequestFailure(opened);
            return;
        }
        Optional<ChatThread> thread = chatService.threadForSeller(
                seller.getUsername(), offer.getListingId(), offer.getBuyerUsername());
        if (thread.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "The chat could not be opened.").showAndWait();
            return;
        }
        setActive(btnRequests, "Offers & Requests");
        VBox page = new VBox(12);
        page.setPadding(new Insets(4));
        Button back = new Button("Back to Offers & Requests");
        back.getStyleClass().addAll("btn-outline", "btn-sm");
        back.setOnAction(event -> showRequests());
        Label heading = new Label(offer.getListingTitle());
        heading.getStyleClass().add("section-title");
        Label participant = new Label("Chat with @" + offer.getBuyerUsername());
        participant.setStyle("-fx-text-fill: #5a5a7a;");
        page.getChildren().addAll(back, heading, participant,
                ChatPane.create(chatService, seller.getUsername(), thread.get(), null));
        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent;");
        contentPane.getChildren().setAll(scroll);
    }

    private void showRequestFailure(ServiceResult result) {
        new Alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages())).showAndWait();
    }

    private static String formatDateTime(LocalDateTime value) {
        return value == null ? "Not provided" : value.format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm"));
    }

    private HBox createListingRow(Listing l) {
        HBox row = new HBox(16);
        row.getStyleClass().add("card");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(14));

        VBox info = new VBox(4);
        HBox.setHgrow(info, Priority.ALWAYS);
        Label title = new Label(l.getTitle());
        title.setStyle("-fx-font-weight: bold; -fx-font-size: 15px;");
        Label meta = new Label(l.getCategory() + " · " + l.getTypeDisplay() + " · " + l.getMeetupLocation());
        meta.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 12px;");
        info.getChildren().addAll(title, meta);

        Label status = new Label(l.getStatus().name().replace('_', ' '));
        status.getStyleClass().add("badge");
        switch (l.getStatus()) {
            case LIVE -> status.getStyleClass().add("badge-live");
            case PENDING_REVIEW -> status.getStyleClass().add("badge-pending");
            case REJECTED -> status.getStyleClass().add("badge-rejected");
            default -> status.getStyleClass().add("badge-sold");
        }

        Button editBtn = new Button("Edit");
        editBtn.getStyleClass().addAll("btn-outline", "btn-sm");
        editBtn.setOnAction(e -> editListing(l));

        Button delBtn = new Button("Delete");
        delBtn.getStyleClass().addAll("btn-danger", "btn-sm");
        delBtn.setOnAction(e -> {
            Alert conf = new Alert(Alert.AlertType.CONFIRMATION, "Delete this listing?");
            conf.showAndWait().ifPresent(r -> {
                if (r == ButtonType.OK) {
                    User me = SessionManager.getCurrentUser();
                    /* BR-24 applies to the seller too: a listing with an accepted offer, a deal or a
                     * waiting offer cannot be removed, and the refusal names the record. */
                    ServiceResult result = listingService.withdrawBySeller(
                            l.getId(), me == null ? null : me.getUsername());
                    if (!result.isSuccess()) {
                        new Alert(Alert.AlertType.WARNING,
                                String.join("\n", result.getMessages())).showAndWait();
                    }
                    showMyListings();
                }
            });
        });

        row.getChildren().addAll(info, status, editBtn, delBtn);
        return row;
    }

    private void editListing(Listing listing) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit Listing");
        dialog.setHeaderText("Update " + listing.getTitle());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<String> type = new ComboBox<>(
                FXCollections.observableArrayList("Sell", "Lend", "Give Away"));
        type.setValue(switch (listing.getType()) {
            case SELL -> "Sell";
            case LEND -> "Lend";
            case GIVEAWAY -> "Give Away";
        });
        ComboBox<String> category = new ComboBox<>(
                FXCollections.observableArrayList(ReferenceData.CATEGORIES));
        category.setValue(listing.getCategory());
        ComboBox<String> condition = new ComboBox<>(
                FXCollections.observableArrayList(ReferenceData.CONDITIONS));
        condition.setValue(listing.getCondition());
        ComboBox<String> meetup = new ComboBox<>(
                FXCollections.observableArrayList(ReferenceData.HKUST_LOCATIONS));
        meetup.setValue(listing.getMeetupLocation());

        TextField name = new TextField(listing.getTitle());
        TextArea description = new TextArea(listing.getDescription());
        description.setPrefRowCount(4);
        TextField price = new TextField(listing.getPrice() == null
                ? "" : String.valueOf(listing.getPrice()));
        TextField lendingDays = new TextField(listing.getLendingDays() == null
                ? "" : String.valueOf(listing.getLendingDays()));
        price.setDisable(listing.getType() != ListingType.SELL);
        lendingDays.setDisable(listing.getType() != ListingType.LEND);
        type.setOnAction(event -> {
            boolean sale = "Sell".equals(type.getValue());
            boolean lend = "Lend".equals(type.getValue());
            price.setDisable(!sale);
            lendingDays.setDisable(!lend);
            if (!sale) price.clear();
            if (!lend) lendingDays.clear();
        });

        VBox form = new VBox(8,
                new Label("Listing Type"), type,
                new Label("Item Name"), name,
                new Label("Category"), category,
                new Label("Condition"), condition,
                new Label("Description"), description,
                new Label("Price (Sell only)"), price,
                new Label("Lending Duration (Lend only)"), lendingDays,
                new Label("Meet-up Location"), meetup);
        form.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(new ScrollPane(form));

        Optional<ButtonType> response = dialog.showAndWait();
        if (response.isEmpty() || response.get() != ButtonType.OK) {
            return;
        }

        Listing edited = new Listing();
        edited.setId(listing.getId());
        edited.setTitle(name.getText().trim());
        edited.setDescription(description.getText());
        edited.setCategory(category.getValue());
        edited.setCondition(condition.getValue());
        edited.setMeetupLocation(meetup.getValue());
        edited.setPhotoPaths(listing.getPhotoPaths());
        try {
            switch (type.getValue()) {
                case "Sell" -> {
                    edited.setType(ListingType.SELL);
                    edited.setPrice(Double.parseDouble(price.getText()));
                }
                case "Lend" -> {
                    edited.setType(ListingType.LEND);
                    edited.setLendingDays(Integer.parseInt(lendingDays.getText()));
                }
                case "Give Away" -> edited.setType(ListingType.GIVEAWAY);
                default -> throw new IllegalArgumentException("Choose a listing type.");
            }
        } catch (NumberFormatException invalidNumber) {
            new Alert(Alert.AlertType.WARNING,
                    "Enter a valid price or lending duration for the selected type.").showAndWait();
            return;
        }

        User user = SessionManager.getCurrentUser();
        boolean hasOpenOffers = listingService.offersFor(listing.getId()).stream()
                .anyMatch(offer -> offer.getStatus().isOpen());
        boolean confirmed = false;
        if (hasOpenOffers) {
            Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                    "Buyers with pending or countered offers will be notified of the changed fields.",
                    ButtonType.OK, ButtonType.CANCEL);
            confirmation.setHeaderText("Confirm listing changes");
            if (confirmation.showAndWait().filter(ButtonType.OK::equals).isEmpty()) {
                return;
            }
            confirmed = true;
        }

        ServiceResult result = listingService.saveSellerEdits(
                edited, user == null ? null : user.getUsername(), confirmed);
        if (!result.isSuccess()) {
            new Alert(Alert.AlertType.WARNING,
                    String.join("\n", result.getMessages())).showAndWait();
        }
        showMyListings();
    }

    @FXML
    private void showCreateListing() {
        setActive(btnCreate, "Create New Listing");
        contentPane.getChildren().clear();

        VBox form = new VBox(12);
        form.setMaxWidth(520);
        form.getStyleClass().add("card");
        form.setPadding(new Insets(20));

        Label title = new Label("Post a new item");
        title.getStyleClass().add("section-title");

        ComboBox<String> typeCombo = new ComboBox<>(FXCollections.observableArrayList("Sell", "Lend", "Give Away"));
        typeCombo.setPromptText("Listing type *");
        typeCombo.setMaxWidth(Double.MAX_VALUE);
        Label priceLabel = new Label("Price (Sell only)");
        Label daysLabel = new Label("Lending Days (Lend only)");

        TextField nameField = new TextField();
        nameField.setPromptText("Item name *");
        ComboBox<String> catCombo = new ComboBox<>(FXCollections.observableArrayList(ReferenceData.CATEGORIES));
        catCombo.setPromptText("Category *");
        catCombo.setMaxWidth(Double.MAX_VALUE);
        ComboBox<String> condCombo = new ComboBox<>(FXCollections.observableArrayList(ReferenceData.CONDITIONS));
        condCombo.setPromptText("Condition *");
        condCombo.setMaxWidth(Double.MAX_VALUE);
        TextArea descArea = new TextArea();
        descArea.setPromptText("Description");
        descArea.setPrefRowCount(3);

        TextField priceField = new TextField();
        priceField.setPromptText("Price (HK$) – required for Sell");
        TextField daysField = new TextField();
        daysField.setPromptText("Lending duration (days) – required for Lend");
        VBox listingDetails = new VBox(12);
        listingDetails.getChildren().addAll(
                new Label("Item Name *"), nameField,
                new Label("Category *"), catCombo,
                new Label("Condition *"), condCombo,
                new Label("Description"), descArea,
                priceLabel, priceField,
                daysLabel, daysField);
        listingDetails.setVisible(false);
        listingDetails.setManaged(false);
        typeCombo.setOnAction(event -> {
            String selectedType = typeCombo.getValue();
            listingDetails.setVisible(selectedType != null);
            listingDetails.setManaged(selectedType != null);
            boolean isSell = "Sell".equals(selectedType);
            boolean isLend = "Lend".equals(selectedType);
            priceLabel.setVisible(isSell);
            priceLabel.setManaged(isSell);
            priceField.setVisible(isSell);
            priceField.setManaged(isSell);
            daysLabel.setVisible(isLend);
            daysLabel.setManaged(isLend);
            daysField.setVisible(isLend);
            daysField.setManaged(isLend);
        });

        ComboBox<String> meetupCombo = new ComboBox<>(FXCollections.observableArrayList(ReferenceData.HKUST_LOCATIONS));
        meetupCombo.setPromptText("Meet-up location *");
        meetupCombo.setMaxWidth(Double.MAX_VALUE);

        List<File> selectedPhotos = new ArrayList<>();
        Label photoCount = new Label();
        VBox photoList = new VBox(4);
        Button addPhotos = new Button("Choose Photos");
        addPhotos.setOnAction(event -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Choose listing photos");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                    "Image files (*.jpg, *.jpeg, *.png, *.webp)",
                    "*.jpg", "*.jpeg", "*.png", "*.webp"));
            List<File> chosen = chooser.showOpenMultipleDialog(contentPane.getScene().getWindow());
            if (chosen == null || chosen.isEmpty()) {
                return;
            }
            if (chosen.size() > PhotoStore.MAX_PHOTOS - selectedPhotos.size()) {
                new Alert(Alert.AlertType.WARNING,
                        "A listing can have up to " + PhotoStore.MAX_PHOTOS + " photos.")
                        .showAndWait();
                return;
            }
            selectedPhotos.addAll(chosen);
            refreshPhotoSelection(photoList, photoCount, selectedPhotos);
        });
        Label photoNote = new Label("Up to 6 photos; JPG, JPEG, PNG or WEBP, 5 MB maximum each.");
        photoNote.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 12px;");
        refreshPhotoSelection(photoList, photoCount, selectedPhotos);

        Button submitBtn = new Button("Submit for Review");
        submitBtn.getStyleClass().add("btn-gold");
        submitBtn.setOnAction(e -> {
            if (typeCombo.getValue() == null || nameField.getText().isBlank() ||
                    catCombo.getValue() == null || condCombo.getValue() == null ||
                    meetupCombo.getValue() == null) {
                new Alert(Alert.AlertType.WARNING, "Please fill all required fields.").showAndWait();
                return;
            }
            User user = SessionManager.getCurrentUser();
            Listing listing = new Listing();
            listing.setTitle(nameField.getText().trim());
            listing.setDescription(descArea.getText());
            listing.setCategory(catCombo.getValue());
            listing.setCondition(condCombo.getValue());
            listing.setMeetupLocation(meetupCombo.getValue());
            listing.setSellerUsername(user.getUsername());
            listing.setSellerFullName(user.getFullName());
            listing.setStatus(ListingStatus.PENDING_REVIEW);

            switch (typeCombo.getValue()) {
                case "Sell" -> {
                    listing.setType(ListingType.SELL);
                    try { listing.setPrice(Double.parseDouble(priceField.getText())); }
                    catch (Exception ex) {
                        new Alert(Alert.AlertType.WARNING, "Valid price required for Sell listings.").showAndWait();
                        return;
                    }
                }
                case "Lend" -> {
                    listing.setType(ListingType.LEND);
                    try { listing.setLendingDays(Integer.parseInt(daysField.getText())); }
                    catch (Exception ex) {
                        new Alert(Alert.AlertType.WARNING, "Valid lending days required.").showAndWait();
                        return;
                    }
                }
                default -> listing.setType(ListingType.GIVEAWAY);
            }
            /* 3.x The submission rules and the notification to the administrators are both
             * ListingService.submitForReview; the field-level failures come back as messages. */
            ServiceResult result = listingService.submitForReview(listing, selectedPhotos);
            if (!result.isSuccess()) {
                new Alert(Alert.AlertType.WARNING,
                        String.join("\n", result.getMessages())).showAndWait();
                return;
            }
            new Alert(Alert.AlertType.INFORMATION,
                    "Listing submitted! Status: Pending Review.\nAn administrator will review it shortly.")
                    .showAndWait();
            showMyListings();
        });

        listingDetails.getChildren().addAll(
                new Label("Meet-up Location *"), meetupCombo,
                new Label("Photos"), photoNote,
                new HBox(8, addPhotos, photoCount), photoList,
                submitBtn);
        form.getChildren().addAll(title,
                new Label("First, choose what you want to do with this item."),
                new Label("Listing Type *"), typeCombo,
                listingDetails);

        ScrollPane scroll = new ScrollPane(form);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    private void refreshPhotoSelection(VBox photoList, Label photoCount, List<File> selectedPhotos) {
        photoCount.setText(selectedPhotos.size() + "/" + PhotoStore.MAX_PHOTOS + " selected");
        photoList.getChildren().clear();
        for (int i = 0; i < selectedPhotos.size(); i++) {
            int photoIndex = i;
            Button remove = new Button("Remove");
            remove.setOnAction(event -> {
                selectedPhotos.remove(photoIndex);
                refreshPhotoSelection(photoList, photoCount, selectedPhotos);
            });
            HBox row = new HBox(8,
                    new Label((i + 1) + ". " + selectedPhotos.get(i).getName()), remove);
            row.setAlignment(Pos.CENTER_LEFT);
            photoList.getChildren().add(row);
        }
    }

    @FXML
    private void showStats() {
        setActive(btnStats, "Seller Stats");
        contentPane.getChildren().clear();

        VBox root = new VBox(20);
        root.setPadding(new Insets(4));

        User user = SessionManager.getCurrentUser();
        if (user == null || listingService == null || reviewService == null || tradeService == null) {
            root.getChildren().add(new Label(
                    "Seller statistics are unavailable while the database is disconnected."));
            contentPane.getChildren().add(root);
            return;
        }
        List<Listing> myListings = listingService.listingsOf(user.getId());
        List<Offer> receivedOffers = tradeService.offersReceivedBySeller(user.getId());
        List<Review> reviews = reviewService.visibleForSeller(user.getId());
        long views = myListings.stream().mapToLong(Listing::getViewCount).sum();
        long completedDeals = tradeService.completedDealsForSeller(user.getId());
        double averageRating = reviews.stream().mapToInt(Review::getRating)
                .average().orElse(0);

        HBox firstMetrics = new HBox(16,
                metricCard("Listings", String.valueOf(myListings.size()), "#003974"),
                metricCard("Views", String.valueOf(views), "#1565c0"),
                metricCard("Offers Received", String.valueOf(receivedOffers.size()), "#2e7d32"));
        HBox secondMetrics = new HBox(16,
                metricCard("Completed Deals", String.valueOf(completedDeals), "#6a1b9a"),
                metricCard("Avg Rating", String.format("%.1f", averageRating), "#A68137"),
                metricCard("Reviews", String.valueOf(reviews.size()), "#455a64"));
        root.getChildren().addAll(firstMetrics, secondMetrics);

        // Bar chart
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        BarChart<String, Number> barChart = new BarChart<>(xAxis, yAxis);
        barChart.setTitle("Your Listings by Category");
        barChart.setLegendVisible(false);
        barChart.setPrefHeight(280);
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        Map<String, Long> listingsByCategory = new TreeMap<>();
        for (Listing listing : myListings) {
            String category = listing.getCategory() == null || listing.getCategory().isBlank()
                    ? "Uncategorized" : listing.getCategory();
            listingsByCategory.merge(category, 1L, Long::sum);
        }
        listingsByCategory.forEach((category, count) ->
                series.getData().add(new XYChart.Data<>(category, count)));
        barChart.getData().add(series);

        // Pie chart
        PieChart pie = new PieChart();
        pie.setTitle("Your Listing Status Distribution");
        pie.setPrefHeight(280);
        for (ListingStatus status : ListingStatus.values()) {
            long count = myListings.stream().filter(listing -> listing.getStatus() == status).count();
            if (count > 0) {
                pie.getData().add(new PieChart.Data(status.getLabel(), count));
            }
        }

        HBox charts = new HBox(20, barChart, pie);
        root.getChildren().add(charts);

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    private VBox metricCard(String label, String value, String color) {
        VBox card = new VBox(4);
        card.getStyleClass().add("card");
        card.setAlignment(Pos.CENTER);
        card.setPrefWidth(140);
        card.setPadding(new Insets(16));
        Label val = new Label(value);
        val.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: " + color + ";");
        Label lbl = new Label(label);
        lbl.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 12px;");
        card.getChildren().addAll(val, lbl);
        return card;
    }

    @FXML
    private void showReviews() {
        setActive(btnReviews, "Reviews & Feedback");
        contentPane.getChildren().clear();

        VBox root = new VBox(12);
        root.setPadding(new Insets(4));

        User user = SessionManager.getCurrentUser();
        if (user == null || reviewService == null) {
            root.getChildren().add(new Label("Reviews are unavailable while the database is disconnected."));
            contentPane.getChildren().add(root);
            return;
        }
        List<Review> reviews = reviewService.receivedBySeller(user.getId());

        if (reviews.isEmpty()) {
            root.getChildren().add(new Label("No reviews yet."));
        } else {
            for (Review r : reviews) {
                VBox item = new VBox(6);
                item.getStyleClass().add("card");
                Label stars = new Label("★".repeat(r.getRating()) + "☆".repeat(5 - r.getRating()));
                stars.setStyle("-fx-text-fill: #A68137; -fx-font-size: 16px;");
                Label comment = new Label(r.getComment());
                comment.setWrapText(true);
                Label meta = new Label("by @" + r.getBuyerUsername() + " · " + r.getListingTitle()
                        + " · " + r.getCreatedAt().format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")));
                meta.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 12px;");
                item.getChildren().addAll(stars, comment, meta);
                if (r.getDealId() != null && !r.getDealId().isBlank()) {
                    item.getChildren().add(new Label("Deal " + r.getDealId()));
                }
                if (r.isHidden()) {
                    Label hidden = new Label("Hidden by administrator"
                            + (r.getHiddenReason() == null ? "" : ": " + r.getHiddenReason()));
                    hidden.setWrapText(true);
                    item.getChildren().add(hidden);
                }
                if (r.getSellerReply() != null && !r.getSellerReply().isBlank()) {
                    Label replyText = new Label("Your reply: " + r.getSellerReply());
                    replyText.setWrapText(true);
                    item.getChildren().add(replyText);
                }
                if (r.isFlagged()) {
                    Label flagStatus = new Label("Flag sent to administrators: " + r.getFlagReason());
                    flagStatus.setWrapText(true);
                    item.getChildren().add(flagStatus);
                }
                HBox actions = new HBox(8);
                if (r.getSellerReply() == null || r.getSellerReply().isBlank()) {
                    Button reply = new Button("Reply");
                    reply.getStyleClass().addAll("btn-outline", "btn-sm");
                    reply.setOnAction(e -> {
                        TextInputDialog dialog = new TextInputDialog();
                        dialog.setTitle("Reply to Review");
                        dialog.setHeaderText("Write a reply (1-" + ReviewService.MAX_SELLER_REPLY_LENGTH
                                + " characters).");
                        dialog.setContentText("Reply:");
                        dialog.showAndWait().ifPresent(text -> {
                            ServiceResult result = reviewService.reply(user.getUsername(), r.getId(), text);
                            if (!result.isSuccess()) {
                                new Alert(Alert.AlertType.WARNING, result.getMessage()).showAndWait();
                            } else {
                                new Alert(Alert.AlertType.INFORMATION, "Reply saved and buyer notified.")
                                        .showAndWait();
                                showReviews();
                            }
                        });
                    });
                    actions.getChildren().add(reply);
                }
                if (!r.isHidden() && !r.isFlagged()) {
                    Button flag = new Button("Flag");
                    flag.getStyleClass().addAll("btn-danger", "btn-sm");
                    flag.setOnAction(e -> {
                        TextInputDialog dialog = new TextInputDialog();
                        dialog.setTitle("Flag Review");
                        dialog.setHeaderText("Explain why this review is inappropriate (1-500 characters).");
                        dialog.setContentText("Reason:");
                        dialog.showAndWait().ifPresent(reason -> {
                            ServiceResult result = reviewService.flag(user.getUsername(), r.getId(), reason);
                            if (!result.isSuccess()) {
                                new Alert(Alert.AlertType.WARNING, result.getMessage()).showAndWait();
                            } else {
                                new Alert(Alert.AlertType.INFORMATION,
                                        "Flag sent to administrators for review.").showAndWait();
                                showReviews();
                            }
                        });
                    });
                    actions.getChildren().add(flag);
                }
                if (!actions.getChildren().isEmpty()) {
                    item.getChildren().add(actions);
                }
                root.getChildren().add(item);
            }
        }
        contentPane.getChildren().add(new ScrollPane(root));
    }

    @FXML
    private void showNotifications() {
        setActive(btnNotifications, "Notifications");
        contentPane.getChildren().clear();
        ComboBox<String> categoryFilter =
                new ComboBox<>(FXCollections.observableArrayList("All"));
        for (NotificationCategory category : NotificationCategory.values()) {
            categoryFilter.getItems().add(category.getLabel());
        }
        categoryFilter.getSelectionModel().selectFirst();

        VBox notificationList = new VBox(8);
        Runnable refresh = () -> fillNotifications(notificationList, categoryFilter.getValue());
        categoryFilter.setOnAction(event -> refresh.run());
        VBox root = new VBox(10, new HBox(10, new Label("Category"), categoryFilter), notificationList);
        root.setPadding(new Insets(4));
        contentPane.getChildren().add(new ScrollPane(root));
        refresh.run();

        User user = SessionManager.getCurrentUser();
        if (user != null && notificationService != null) {
            notificationService.markAllRead(user.getUsername());
            refreshNotificationBadge();
        }
    }

    private void fillNotifications(VBox notificationList, String categoryLabel) {
        notificationList.getChildren().clear();
        User user = SessionManager.getCurrentUser();
        if (user == null || notificationService == null) {
            notificationList.getChildren().add(new Label("No notifications yet."));
            return;
        }
        NotificationCategory category = null;
        if (!"All".equals(categoryLabel)) {
            for (NotificationCategory candidate : NotificationCategory.values()) {
                if (candidate.getLabel().equals(categoryLabel)) {
                    category = candidate;
                    break;
                }
            }
        }
        List<Notification> notifications = notificationService.forUser(user.getUsername(), category);
        if (notifications.isEmpty()) {
            notificationList.getChildren().add(new Label("No notifications in this category."));
            return;
        }
        for (Notification notification : notifications) {
            VBox item = new VBox(4);
            item.getStyleClass().add("notif-item");
            Label title = new Label(notification.getTitle());
            title.setStyle("-fx-font-weight: bold;");
            Label message = new Label(notification.getMessage());
            message.setWrapText(true);
            message.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 13px;");
            String timestamp = notification.getTimestamp() == null ? ""
                    : notification.getTimestamp().format(DateTimeFormatter.ofPattern("dd MMM HH:mm"));
            Label meta = new Label(notification.getCategoryLabel() + " · " + timestamp);
            meta.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 11px;");
            item.getChildren().addAll(title, message, meta);
            if ("listing".equals(notification.getTargetType())
                    && notification.getTargetId() != null) {
                boolean requestNotification = notification.getCategory() == NotificationCategory.OFFER
                        || notification.getCategory() == NotificationCategory.CHAT;
                Button open = new Button(requestNotification
                        ? "Open offers & requests" : "Open listing");
                open.getStyleClass().addAll("btn-outline", "btn-sm");
                if (requestNotification) {
                    open.setOnAction(event -> showRequests(notification.getTargetId()));
                } else {
                    open.setOnAction(event -> showListingDetails(notification.getTargetId()));
                }
                item.getChildren().add(open);
            }
            notificationList.getChildren().add(item);
        }
    }

    private void refreshNotificationBadge() {
        if (unreadNotificationBadge == null || notificationService == null) {
            return;
        }
        User user = SessionManager.getCurrentUser();
        int unreadCount = user == null ? 0 : notificationService.countUnread(user.getUsername());
        unreadNotificationBadge.setText(unreadCount > 99 ? "99+" : Integer.toString(unreadCount));
        unreadNotificationBadge.setVisible(unreadCount > 0);
        unreadNotificationBadge.setManaged(unreadCount > 0);
    }

    @FXML
    private void showProfile() {
        setActive(btnProfile, "My Profile");
        contentPane.getChildren().clear();
        User user = SessionManager.getCurrentUser();
        if (userService == null || user == null) {
            contentPane.getChildren().add(new Label("The database is not connected."));
            return;
        }
        VBox form = new VBox(12);
        form.setMaxWidth(420);
        form.getStyleClass().add("card");
        form.setPadding(new Insets(20));
        form.getChildren().add(new Label("Edit Seller Profile") {{ getStyleClass().add("section-title"); }});

        TextField name = new TextField(user.getFullName());
        TextField username = new TextField(user.getUsername());
        username.setEditable(false);
        PasswordField currentPass = new PasswordField();
        currentPass.setPromptText("Current password (required to change password)");
        PasswordField pass = new PasswordField();
        pass.setPromptText("New password (optional)");
        PasswordField confirmPass = new PasswordField();
        confirmPass.setPromptText("Confirm new password");
        TextArea bio = new TextArea(user.getBio() == null ? "" : user.getBio());
        bio.setPromptText("Seller bio (up to 500 characters)");
        bio.setPrefRowCount(3);
        ListView<String> meetups = new ListView<>(
                FXCollections.observableArrayList(ReferenceData.HKUST_LOCATIONS));
        meetups.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        meetups.setPrefHeight(170);
        for (String location : user.getPreferredMeetupLocations()) {
            meetups.getSelectionModel().select(location);
        }

        Button save = new Button("Save Changes");
        save.getStyleClass().add("btn-gold");
        save.setOnAction(e -> {
            ServiceResult result = userService.updateSellerProfileWithMeetups(user.getUsername(),
                    currentPass.getText(), name.getText(), pass.getText(), confirmPass.getText(),
                    bio.getText(), List.copyOf(meetups.getSelectionModel().getSelectedItems()));
            if (!result.isSuccess()) {
                new Alert(Alert.AlertType.WARNING,
                        String.join("\n", result.getMessages())).showAndWait();
                return;
            }
            currentPass.clear();
            pass.clear();
            confirmPass.clear();
            new Alert(Alert.AlertType.INFORMATION, "Profile updated.").showAndWait();
            showProfile();
        });

        form.getChildren().addAll(
                new Label("Username"), username,
                new Label("Full Name"), name,
                new Label("Current Password"), currentPass,
                new Label("New Password"), pass,
                new Label("Confirm New Password"), confirmPass,
                new Label("Bio"), bio,
                new Label("Preferred Meet-up Locations (select multiple with Ctrl/Shift)"), meetups,
                save);
        ScrollPane scroll = new ScrollPane(form);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent;");
        contentPane.getChildren().add(scroll);
    }

    @FXML
    private void logout() {
        SessionManager.logout();
        SceneManager.showWelcome();
    }
}
