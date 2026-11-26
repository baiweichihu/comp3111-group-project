package com.hkust.marketplace.controllers.seller;

import com.hkust.marketplace.models.*;
import com.hkust.marketplace.services.ListingService;
import com.hkust.marketplace.services.NotificationService;
import com.hkust.marketplace.services.PhotoStore;
import com.hkust.marketplace.services.ReviewService;
import com.hkust.marketplace.services.ServiceResult;
import com.hkust.marketplace.services.UserService;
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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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

    @FXML private StackPane contentPane;
    @FXML private Label pageTitle;
    @FXML private Label welcomeLabel;
    @FXML private Button btnListings, btnCreate, btnStats, btnReviews, btnNotifications, btnProfile;

    private Button currentActiveBtn;

    /** Used by a loader without a controller factory; the screen then says it is not connected. */
    public SellerDashboardController() {
        this(null, null, null, null);
    }

    /**
     * @param listingService      the seller's own listings and their submission rules
     * @param reviewService       the ratings this seller received
     * @param notificationService the seller's own board
     */
    public SellerDashboardController(ListingService listingService, ReviewService reviewService,
                                     NotificationService notificationService) {
        this(listingService, reviewService, notificationService, null);
    }

    /**
     * @param listingService      the seller's own listings and their submission rules
     * @param reviewService       the ratings this seller received
     * @param notificationService the seller's own board
     * @param userService         the seller's own account and profile rules
     */
    public SellerDashboardController(ListingService listingService, ReviewService reviewService,
                                     NotificationService notificationService, UserService userService) {
        this.listingService = listingService;
        this.reviewService = reviewService;
        this.notificationService = notificationService;
        this.userService = userService;
    }

    @FXML
    public void initialize() {
        User user = SessionManager.getCurrentUser();
        if (user != null) welcomeLabel.setText("Hello, " + user.getFullName());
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
                : listingService.listingsOf(user.getId());

        if (myListings.isEmpty()) {
            Label empty = new Label("You have not posted any listings yet.");
            empty.setStyle("-fx-text-fill: #5a5a7a;");
            root.getChildren().add(empty);
        } else {
            for (Listing l : myListings) {
                root.getChildren().add(createListingRow(l));
            }
        }
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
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

        form.getChildren().addAll(title,
                new Label("Listing Type *"), typeCombo,
                new Label("Item Name *"), nameField,
                new Label("Category *"), catCombo,
                new Label("Condition *"), condCombo,
                new Label("Description"), descArea,
                new Label("Price (Sell only)"), priceField,
                new Label("Lending Days (Lend only)"), daysField,
                new Label("Meet-up Location *"), meetupCombo,
                new Label("Photos"), photoNote,
                new HBox(8, addPhotos, photoCount), photoList,
                submitBtn);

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
        List<Listing> myListings = user == null
                ? List.of()
                : listingService.listingsOf(user.getId());

        // Metric cards
        HBox metrics = new HBox(16);
        metrics.getChildren().addAll(
                metricCard("Listings", String.valueOf(myListings.size()), "#003974"),
                metricCard("Avg Rating", String.format("%.1f", user != null ? user.getAverageRating() : 0), "#A68137"),
                metricCard("Reviews", String.valueOf(user != null ? user.getRatingCount() : 0), "#2e7d32"),
                metricCard("Views (demo)", "128", "#1565c0")
        );
        root.getChildren().add(metrics);

        // Bar chart
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        BarChart<String, Number> barChart = new BarChart<>(xAxis, yAxis);
        barChart.setTitle("Listings by Category (demo data)");
        barChart.setLegendVisible(false);
        barChart.setPrefHeight(280);
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.getData().add(new XYChart.Data<>("Textbooks", 3));
        series.getData().add(new XYChart.Data<>("Electronics", 5));
        series.getData().add(new XYChart.Data<>("Furniture", 2));
        series.getData().add(new XYChart.Data<>("Others", 1));
        barChart.getData().add(series);

        // Pie chart
        PieChart pie = new PieChart();
        pie.setTitle("Listing Status Distribution");
        pie.setPrefHeight(280);
        pie.getData().add(new PieChart.Data("Live", 4));
        pie.getData().add(new PieChart.Data("Pending", 1));
        pie.getData().add(new PieChart.Data("Sold", 2));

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
        /* BR-28: the seller sees the reviews that are visible; a hidden one is kept for the
         * administrator and no longer counts towards the average. */
        List<Review> reviews = user == null
                ? List.of()
                : reviewService.visibleForSeller(user.getId());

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
                Label meta = new Label("by @" + r.getBuyerUsername() + " · " + r.getListingTitle());
                meta.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 12px;");
                HBox actions = new HBox(8);
                Button reply = new Button("Reply");
                reply.getStyleClass().addAll("btn-outline", "btn-sm");
                reply.setOnAction(e -> new Alert(Alert.AlertType.INFORMATION, "Reply sent to buyer (demo).").showAndWait());
                Button flag = new Button("Flag");
                flag.getStyleClass().addAll("btn-danger", "btn-sm");
                flag.setOnAction(e -> new Alert(Alert.AlertType.INFORMATION, "Review flagged for admin (demo).").showAndWait());
                actions.getChildren().addAll(reply, flag);
                item.getChildren().addAll(stars, comment, meta, actions);
                root.getChildren().add(item);
            }
        }
        contentPane.getChildren().add(new ScrollPane(root));
    }

    @FXML
    private void showNotifications() {
        setActive(btnNotifications, "Notifications");
        contentPane.getChildren().clear();
        VBox root = new VBox(12);
        root.setPadding(new Insets(4));
        User user = SessionManager.getCurrentUser();
        List<Notification> notifs = notificationService
                .forUser(user != null ? user.getUsername() : "");
        if (notifs.isEmpty()) {
            root.getChildren().add(new Label("No notifications."));
        } else {
            for (Notification n : notifs) {
                VBox item = new VBox(4);
                item.getStyleClass().add("notif-item");
                Label t = new Label(n.getTitle());
                t.setStyle("-fx-font-weight: bold;");
                Label m = new Label(n.getMessage());
                m.setWrapText(true);
                m.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 13px;");
                Label meta = new Label(n.getCategoryLabel() + " · " +
                        n.getTimestamp().format(DateTimeFormatter.ofPattern("dd MMM HH:mm")));
                meta.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 11px;");
                item.getChildren().addAll(t, m, meta);
                root.getChildren().add(item);
            }
        }
        contentPane.getChildren().add(new ScrollPane(root));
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
        ComboBox<String> meetup = new ComboBox<>(FXCollections.observableArrayList(ReferenceData.HKUST_LOCATIONS));
        if (user.getPreferredMeetup() != null) meetup.setValue(user.getPreferredMeetup());
        meetup.setMaxWidth(Double.MAX_VALUE);

        Button save = new Button("Save Changes");
        save.getStyleClass().add("btn-gold");
        save.setOnAction(e -> {
            ServiceResult result = userService.updateSellerProfile(user.getUsername(),
                    currentPass.getText(), name.getText(), pass.getText(), confirmPass.getText(),
                    bio.getText(), meetup.getValue());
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
                new Label("Preferred Meet-up"), meetup,
                save);
        contentPane.getChildren().add(form);
    }

    @FXML
    private void logout() {
        SessionManager.logout();
        SceneManager.showWelcome();
    }
}
