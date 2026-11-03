package com.hkust.marketplace.controllers.admin;

import com.hkust.marketplace.models.*;
import com.hkust.marketplace.utils.DummyDataService;
import com.hkust.marketplace.utils.SceneManager;
import com.hkust.marketplace.ui.DialogService;
import com.hkust.marketplace.utils.SessionManager;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.Window;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class AdminDashboardController {

    /* 3.2.2 Shown when a demo photo path has no file behind it. */
    private static final String FALLBACK_IMAGE = "/images/hkust_logo.png";

    /* 3.2.6 Longest accepted moderation reason (BR-19). */
    private static final int MAX_REASON_LENGTH = 500;

    @FXML private StackPane contentPane;
    @FXML private Label pageTitle;
    @FXML private Label welcomeLabel;
    @FXML private Button btnReview, btnAllListings, btnUsers, btnDeals, btnRatings, btnNotifications, btnProfile;

    private Button currentActiveBtn;

    @FXML
    public void initialize() {
        User user = SessionManager.getCurrentUser();
        if (user != null) welcomeLabel.setText("Admin: " + user.getFullName());
        currentActiveBtn = btnReview;
        showReview();
    }

    private void setActive(Button btn, String title) {
        if (currentActiveBtn != null) currentActiveBtn.getStyleClass().remove("sidebar-btn-active");
        btn.getStyleClass().add("sidebar-btn-active");
        currentActiveBtn = btn;
        pageTitle.setText(title);
    }

    @FXML
    private void showReview() {
        setActive(btnReview, "Listing Review & Approval");
        contentPane.getChildren().clear();

        VBox root = new VBox(14);
        root.setPadding(new Insets(4));

        /* 3.2.1 Oldest submission first; a null postedAt sorts last instead of failing (UC-A1 step 2). */
        List<Listing> pending = DummyDataService.getInstance().getPendingListings();
        pending.sort(Comparator.comparing(Listing::getPostedAt,
                Comparator.nullsLast(Comparator.naturalOrder())));

        /* 3.2.10 The count stays on screen when the queue is empty, so A1 differs only in the body below. */
        Label count = new Label(pending.size() == 1
                ? "1 submission awaiting review"
                : pending.size() + " submissions awaiting review");
        count.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 13px;");
        root.getChildren().add(count);

        if (pending.isEmpty()) {
            /* 3.2.9 A1: nothing to review; All Listings and Add Listing stay reachable on the sidebar. */
            Label empty = new Label("No listings awaiting review. All Listings and Add Listing remain available on the left.");
            empty.setStyle("-fx-text-fill: #2e7d32; -fx-font-size: 15px;");
            empty.setWrapText(true);
            root.getChildren().add(empty);
        } else {
            for (Listing l : pending) {
                root.getChildren().add(createPendingCard(l));
            }
        }
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    /* 3.2.2 Demo photo paths carry no file, so an unresolvable path falls back to the logo. */
    private Image loadImage(String src) {
        Image img = decodeImage(resolveUrl(src));
        return img != null ? img : decodeImage(resolveUrl(FALLBACK_IMAGE));
    }

    private URL resolveUrl(String src) {
        if (src == null || src.isBlank()) {
            return null;
        }
        URL resource = getClass().getResource(src);
        if (resource != null) {
            return resource;
        }
        File file = new File(src);
        if (!file.isFile()) {
            return null;
        }
        try {
            return file.toURI().toURL();
        } catch (MalformedURLException e) {
            return null;
        }
    }

    private Image decodeImage(URL url) {
        if (url == null) {
            return null;
        }
        try {
            Image img = new Image(url.toExternalForm());
            return img.isError() ? null : img;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /* 3.2.3 UC-A1 step 4.1.2: every field, every photo, the seller record, the live count and an
     * earlier rejection reason. Read-only, so nothing is stored when the dialog closes. */
    private void showReviewDetails(Listing l) {
        VBox body = new VBox(12);
        body.setPadding(new Insets(16));
        body.setPrefWidth(520);

        Label title = new Label(l.getTitle());
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        title.setWrapText(true);

        GridPane fields = new GridPane();
        fields.setHgap(14);
        fields.setVgap(6);
        int row = 0;
        addField(fields, row++, "Category", l.getCategory());
        addField(fields, row++, "Condition", l.getCondition());
        addField(fields, row++, "Type", l.getTypeDisplay());
        if (l.getType() == ListingType.SELL) {
            addField(fields, row++, "Price", l.getPriceDisplay());
        }
        if (l.getType() == ListingType.LEND) {
            addField(fields, row++, "Lending days", String.valueOf(l.getLendingDays()));
        }
        addField(fields, row++, "Meet-up", l.getMeetupLocation());
        addField(fields, row++, "Submitted", formatDateTime(l.getPostedAt()));
        addField(fields, row++, "Status", l.getStatusDisplay());
        addField(fields, row++, "Views", String.valueOf(l.getViewCount()));

        User seller = DummyDataService.getInstance().findUser(l.getSellerUsername());
        GridPane sellerFields = new GridPane();
        sellerFields.setHgap(14);
        sellerFields.setVgap(6);
        int sellerRow = 0;
        addField(sellerFields, sellerRow++, "Username", seller == null ? "Unknown" : seller.getUsername());
        addField(sellerFields, sellerRow++, "Full name", seller == null ? "Unknown" : seller.getFullName());
        addField(sellerFields, sellerRow++, "Account state", seller == null
                ? "Unknown"
                : (seller.isActive() ? "Active" : "Deactivated"));
        addField(sellerFields, sellerRow++, "Live listings",
                String.valueOf(countLiveListings(l.getSellerUsername())));

        Label sellerHeading = new Label("Seller");
        sellerHeading.getStyleClass().add("section-title");

        Label descriptionHeading = new Label("Description");
        descriptionHeading.getStyleClass().add("section-title");
        Label description = new Label(l.getDescription() == null ? "-" : l.getDescription());
        description.setWrapText(true);

        body.getChildren().addAll(title, photoStrip(l.getPhotoPaths()), fields, sellerHeading, sellerFields);

        String rejectionReason = earlierRejectionReason(l);
        if (rejectionReason != null) {
            Label reason = new Label("Earlier rejection: " + rejectionReason);
            reason.setWrapText(true);
            reason.setStyle("-fx-text-fill: #c62828;");
            body.getChildren().add(reason);
        }
        body.getChildren().addAll(descriptionHeading, description);

        showDialog("Listing Details", "Submission by @" + l.getSellerUsername(), body);
    }

    /* 3.3.4 UC-A2 step 6: account record, listings, deals and the reviews the user wrote or
     * received. Reached from the review queue (A3 step 2) and, later, from Manage All Users. */
    private void showUserDetails(User u) {
        VBox body = new VBox(12);
        body.setPadding(new Insets(16));
        body.setPrefWidth(520);

        Label heading = new Label(u.getFullName() + "  (@" + u.getUsername() + ")");
        heading.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        heading.setWrapText(true);

        GridPane account = new GridPane();
        account.setHgap(14);
        account.setVgap(6);
        int row = 0;
        addField(account, row++, "Role", u.getRole() == null ? "-" : u.getRole().name());
        addField(account, row++, "Account state", u.isActive() ? "Active" : "Deactivated");
        addField(account, row++, "Registered", formatDateTime(u.getCreatedAt()));
        if (u.getRole() == UserRole.SELLER) {
            addField(account, row++, "Average rating", u.getRatingCount() == 0
                    ? "No rating yet"
                    : String.format("%.2f from %d review(s)", u.getAverageRating(), u.getRatingCount()));
        }

        List<String> listings = DummyDataService.getInstance().getListingsBySeller(u.getUsername()).stream()
                .map(l -> l.getTitle() + " · " + l.getStatusDisplay() + " · " + formatDateTime(l.getPostedAt()))
                .toList();
        List<String> deals = DummyDataService.getInstance().getDealsForUser(u.getUsername()).stream()
                .map(d -> d.getListingTitle() + " · "
                        + (u.getUsername().equalsIgnoreCase(d.getBuyerUsername()) ? "as buyer" : "as seller")
                        + " · " + d.getStatus())
                .toList();
        List<String> received = DummyDataService.getInstance().getReviewsReceivedBy(u.getUsername()).stream()
                .map(r -> "★".repeat(Math.max(0, r.getRating())) + " by @" + r.getBuyerUsername()
                        + " · " + (r.getComment() == null ? "" : r.getComment())
                        + (r.isHidden() ? "  [hidden]" : ""))
                .toList();
        List<String> written = DummyDataService.getInstance().getReviewsWrittenBy(u.getUsername()).stream()
                .map(r -> "★".repeat(Math.max(0, r.getRating())) + " to @" + r.getSellerUsername()
                        + " · " + (r.getComment() == null ? "" : r.getComment()))
                .toList();

        body.getChildren().addAll(heading, account,
                section("Listings", listings),
                section("Deals", deals),
                section("Reviews received", received),
                section("Reviews written", written));

        showDialog("Account Details", "Record of @" + u.getUsername(), body);
    }

    private VBox section(String heading, List<String> lines) {
        VBox box = new VBox(4);
        Label title = new Label(heading);
        title.getStyleClass().add("section-title");
        box.getChildren().add(title);
        if (lines.isEmpty()) {
            Label none = new Label("None.");
            none.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 12px;");
            box.getChildren().add(none);
            return box;
        }
        for (String line : lines) {
            Label item = new Label(line);
            item.setWrapText(true);
            item.setStyle("-fx-font-size: 12px;");
            box.getChildren().add(item);
        }
        return box;
    }

    private void showDialog(String title, String header, VBox body) {
        ScrollPane scroll = new ScrollPane(body);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(520);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        dialog.initOwner(ownerWindow());
        dialog.getDialogPane().setContent(scroll);
        dialog.getDialogPane().getButtonTypes().add(
                new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE));
        dialog.showAndWait();
    }

    private String currentAdminUsername() {
        User admin = SessionManager.getCurrentUser();
        return admin == null ? null : admin.getUsername();
    }

    private void addField(GridPane grid, int row, String name, String value) {
        Label key = new Label(name);
        key.setStyle("-fx-font-weight: bold;");
        Label text = new Label(value == null || value.isBlank() ? "-" : value);
        text.setWrapText(true);
        grid.addRow(row, key, text);
    }

    /* 3.2.3 Every photo is listed; an empty list still shows the placeholder so the row is visible. */
    private HBox photoStrip(List<String> paths) {
        HBox photos = new HBox(8);
        if (paths == null || paths.isEmpty()) {
            photos.getChildren().add(thumbnail(null));
            return photos;
        }
        for (String path : paths) {
            photos.getChildren().add(thumbnail(path));
        }
        return photos;
    }

    private ImageView thumbnail(String path) {
        ImageView view = new ImageView(loadImage(path));
        view.setFitWidth(120);
        view.setPreserveRatio(true);
        return view;
    }

    private long countLiveListings(String username) {
        if (username == null) {
            return 0;
        }
        return DummyDataService.getInstance().getListingsBySeller(username).stream()
                .filter(listing -> listing.getStatus() == ListingStatus.LIVE)
                .count();
    }

    /* 3.2.3 The reason survives an approval, so it is shown only while the listing has not gone live. */
    private String earlierRejectionReason(Listing l) {
        String reason = l.getRejectionReason();
        boolean relevant = l.getStatus() == ListingStatus.REJECTED
                || l.getStatus() == ListingStatus.PENDING_REVIEW;
        return relevant && reason != null && !reason.isBlank() ? reason : null;
    }

    private String formatDateTime(LocalDateTime time) {
        return time == null ? "-" : time.format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm"));
    }

    private String firstPhotoPath(Listing l) {
        List<String> paths = l.getPhotoPaths();
        return paths == null || paths.isEmpty() ? null : paths.get(0);
    }

    private Window ownerWindow() {
        return contentPane.getScene() == null ? null : contentPane.getScene().getWindow();
    }

    /* 3.2.8 A2: true when the listing is no longer PENDING_REVIEW, so no decision may be stored. */
    private boolean hasStatusConflict(Listing l) {
        Listing current = DummyDataService.getInstance().findListing(l.getId());
        if (current == null) {
            new Alert(Alert.AlertType.ERROR,
                    "This listing no longer exists; no decision was stored.").showAndWait();
            return true;
        }
        if (current.getStatus() != ListingStatus.PENDING_REVIEW) {
            new Alert(Alert.AlertType.ERROR,
                    "This listing is now '" + current.getStatusDisplay()
                            + "'; no decision was stored.").showAndWait();
            return true;
        }
        return false;
    }

    private VBox createPendingCard(Listing l) {
        /* 3.2.2 Every field of UC-A1 step 2, including the status label and one photo. */
        VBox card = new VBox(10);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(16));

        Label title = new Label(l.getTitle());
        title.setStyle("-fx-font-weight: bold; -fx-font-size: 16px;");

        Label meta = new Label(String.format("Seller: %s (@%s)  ·  %s  ·  %s  ·  %s",
                l.getSellerFullName(), l.getSellerUsername(),
                l.getCategory(), l.getTypeDisplay(), l.getMeetupLocation()));
        meta.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 12px;");

        Label status = new Label(l.getStatusDisplay());
        status.setStyle("-fx-text-fill: #b26a00; -fx-font-size: 12px; -fx-font-weight: bold;");

        Label submitted = new Label("Submitted: " + formatDateTime(l.getPostedAt()));
        submitted.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 11px;");

        ImageView photo = thumbnail(firstPhotoPath(l));

        /* 3.2.3 UC-A1 step 4.1.2 opens the read-only detail view. */
        Button viewDetails = new Button("View Details");
        viewDetails.getStyleClass().addAll("btn-outline", "btn-sm");
        viewDetails.setOnAction(e -> showReviewDetails(l));

        HBox actions = new HBox(10);
        Button approve = new Button("Approve");
        approve.getStyleClass().addAll("btn-success", "btn-sm");

        /* 3.2.7 A3: a deactivated seller blocks APPROVE, and the reason stays on screen. */
        User seller = DummyDataService.getInstance().findUser(l.getSellerUsername());
        boolean sellerUsable = seller != null && seller.isActive();
        approve.setDisable(!sellerUsable);

        Label approveBlocked = new Label(seller == null
                ? "The seller account no longer exists, so this submission cannot be approved."
                : "The seller account is deactivated, so this submission cannot be approved.");
        approveBlocked.setStyle("-fx-text-fill: #c62828; -fx-font-size: 11px;");
        approveBlocked.setWrapText(true);

        /* 3.2.7 A3 step 2: the account can still be opened, so the administrator can reactivate it. */
        Button openSeller = new Button("Open account");
        openSeller.getStyleClass().addAll("btn-outline", "btn-sm");
        openSeller.setVisible(seller != null);
        openSeller.setManaged(seller != null);
        openSeller.setOnAction(e -> showUserDetails(seller));

        HBox sellerNotice = new HBox(10, approveBlocked, openSeller);
        sellerNotice.setAlignment(Pos.CENTER_LEFT);
        sellerNotice.setVisible(!sellerUsable);
        sellerNotice.setManaged(!sellerUsable);

        approve.setOnAction(e -> {
            /* 3.2.8 A2 is checked before the confirmation and again before storing the decision. */
            if (hasStatusConflict(l)) {
                showReview();
                return;
            }
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "Approve this listing?");
            ButtonType choice = confirm.showAndWait().orElse(ButtonType.CANCEL);
            if (choice != ButtonType.OK) {
                return;   /* A5: the listing stays PENDING_REVIEW and nothing is stored. */
            }
            if (hasStatusConflict(l)) {
                showReview();
                return;
            }
            User currentSeller = DummyDataService.getInstance().findUser(l.getSellerUsername());
            if (currentSeller == null || !currentSeller.isActive()) {
                /* A3: the seller was deactivated while this card was open. */
                new Alert(Alert.AlertType.WARNING,
                        "The seller account is deactivated; the listing was not approved.").showAndWait();
                showReview();
                return;
            }
            /* 3.2.4 Approval: Live at once, which is what makes the listing public (BR-6); the
             * deciding administrator and the moment are recorded on the listing (4.1.10). */
            l.setStatus(ListingStatus.LIVE);
            l.setReviewedAt(LocalDateTime.now());
            l.setReviewedBy(currentAdminUsername());
            DummyDataService.getInstance().updateListing(l);
            DummyDataService.getInstance().addNotification(new Notification(
                    l.getSellerUsername(), "Listing Approved",
                    "Your listing '" + l.getTitle() + "' is now live!", NotificationCategory.SUBMISSION));
            showReview();
        });

        Button reject = new Button("Reject");
        reject.getStyleClass().addAll("btn-danger", "btn-sm");
        reject.setOnAction(e -> {
            /* 3.2.5 A5 comes first: cancelling at either step must leave the submission pending. */
            if (hasStatusConflict(l)) {
                showReview();
                return;
            }
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "Reject this listing?");
            ButtonType choice = confirm.showAndWait().orElse(ButtonType.CANCEL);
            if (choice != ButtonType.OK) {
                return;
            }
            /* 3.2.6 The shared dialog enforces BR-19: trimmed, non-empty, at most 500 characters. */
            Optional<String> reason = DialogService.promptReason(ownerWindow(), "Rejection Reason",
                    "Reason for rejecting '" + l.getTitle() + "'", MAX_REASON_LENGTH);
            if (reason.isEmpty()) {
                return;
            }
            if (hasStatusConflict(l)) {
                showReview();
                return;
            }
            l.setStatus(ListingStatus.REJECTED);
            l.setRejectionReason(reason.get());
            l.setReviewedAt(LocalDateTime.now());
            l.setReviewedBy(currentAdminUsername());
            DummyDataService.getInstance().updateListing(l);
            DummyDataService.getInstance().addNotification(new Notification(
                    l.getSellerUsername(), "Listing Rejected",
                    "Your listing '" + l.getTitle() + "' was rejected. Reason: " + reason.get(),
                    NotificationCategory.SUBMISSION));
            showReview();
        });

        actions.getChildren().addAll(viewDetails, approve, reject);
        card.getChildren().addAll(title, meta, status, submitted, photo, sellerNotice, actions);
        return card;
    }

    @FXML
    private void showAllListings() {
        setActive(btnAllListings, "Manage All Listings");
        contentPane.getChildren().clear();

        VBox root = new VBox(12);
        root.setPadding(new Insets(4));

        Button addBtn = new Button("+ Add Listing (on behalf of seller)");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setOnAction(e -> new Alert(Alert.AlertType.INFORMATION,
                "Admin can create a listing on behalf of a seller here.\nSame form fields as Seller Create Listing.\n(UI placeholder)").showAndWait());
        root.getChildren().add(addBtn);

        for (Listing l : DummyDataService.getInstance().getAllListings()) {
            HBox row = new HBox(12);
            row.getStyleClass().add("card");
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(12));

            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label t = new Label(l.getTitle());
            t.setStyle("-fx-font-weight: bold;");
            Label m = new Label(l.getSellerFullName() + " · " + l.getTypeDisplay() + " · " + l.getStatus());
            m.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 12px;");
            info.getChildren().addAll(t, m);

            Button edit = new Button("Edit");
            edit.getStyleClass().addAll("btn-outline", "btn-sm");
            edit.setOnAction(e -> new Alert(Alert.AlertType.INFORMATION, "Edit listing dialog (demo).").showAndWait());

            Button remove = new Button("Remove");
            remove.getStyleClass().addAll("btn-danger", "btn-sm");
            remove.setOnAction(e -> {
                Alert conf = new Alert(Alert.AlertType.CONFIRMATION, "Permanently remove this listing?");
                conf.showAndWait().ifPresent(r -> {
                    if (r == ButtonType.OK) {
                        DummyDataService.getInstance().removeListing(l.getId());
                        showAllListings();
                    }
                });
            });

            row.getChildren().addAll(info, edit, remove);
            root.getChildren().add(row);
        }
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    @FXML
    private void showUsers() {
        setActive(btnUsers, "Manage All Users");
        contentPane.getChildren().clear();

        VBox root = new VBox(12);
        root.setPadding(new Insets(4));

        for (User u : DummyDataService.getInstance().getAllUsers()) {
            if (u.getRole() == UserRole.ADMIN) continue;

            HBox row = new HBox(12);
            row.getStyleClass().add("card");
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(12));

            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label name = new Label(u.getFullName() + " (@" + u.getUsername() + ")");
            name.setStyle("-fx-font-weight: bold;");
            Label role = new Label(u.getRole().name() + (u.isActive() ? " · Active" : " · Deactivated"));
            role.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 12px;");
            info.getChildren().addAll(name, role);

            Button edit = new Button("Edit");
            edit.getStyleClass().addAll("btn-outline", "btn-sm");
            edit.setOnAction(e -> new Alert(Alert.AlertType.INFORMATION, "Edit user dialog (demo).").showAndWait());

            Button toggle = new Button(u.isActive() ? "Deactivate" : "Activate");
            toggle.getStyleClass().addAll(u.isActive() ? "btn-danger" : "btn-success", "btn-sm");
            toggle.setOnAction(e -> {
                u.setActive(!u.isActive());
                showUsers();
            });

            Button delete = new Button("Delete");
            delete.getStyleClass().addAll("btn-danger", "btn-sm");
            delete.setOnAction(e -> {
                Alert conf = new Alert(Alert.AlertType.CONFIRMATION,
                        "Permanently delete user @" + u.getUsername() + "?");
                conf.showAndWait().ifPresent(r -> {
                    if (r == ButtonType.OK) {
                        u.setActive(false);
                        new Alert(Alert.AlertType.INFORMATION, "User deactivated (demo safety).").showAndWait();
                        showUsers();
                    }
                });
            });

            row.getChildren().addAll(info, edit, toggle, delete);
            root.getChildren().add(row);
        }
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    @FXML
    private void showDeals() {
        setActive(btnDeals, "All Deals Record");
        contentPane.getChildren().clear();

        VBox root = new VBox(12);
        root.setPadding(new Insets(4));

        HBox filters = new HBox(10);
        filters.setAlignment(Pos.CENTER_LEFT);
        TextField search = new TextField();
        search.setPromptText("Search by item / user...");
        ComboBox<String> typeFilter = new ComboBox<>(FXCollections.observableArrayList("All Types", "Sell", "Lend", "Giveaway"));
        typeFilter.getSelectionModel().selectFirst();
        filters.getChildren().addAll(search, typeFilter);
        root.getChildren().add(filters);

        TableView<String[]> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        String[] headers = {"Item", "Buyer", "Seller", "Type", "Status", "Date"};
        for (int i = 0; i < headers.length; i++) {
            final int idx = i;
            TableColumn<String[], String> col = new TableColumn<>(headers[i]);
            col.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue()[idx]));
            table.getColumns().add(col);
        }
        table.setItems(FXCollections.observableArrayList(
                new String[]{"Calculus Textbook", "alice", "charlie", "Sell", "Accepted", "2026-01-15"},
                new String[]{"USB Hub", "bob", "diana", "Giveaway", "Completed", "2025-12-01"}
        ));
        root.getChildren().add(table);
        contentPane.getChildren().add(root);
    }

    @FXML
    private void showRatings() {
        setActive(btnRatings, "Seller Ratings Overview");
        contentPane.getChildren().clear();

        VBox root = new VBox(12);
        root.setPadding(new Insets(4));

        HBox filters = new HBox(10);
        TextField userFilter = new TextField();
        userFilter.setPromptText("Filter by seller...");
        ComboBox<String> scoreFilter = new ComboBox<>(FXCollections.observableArrayList(
                "All scores", "5 stars", "4 stars", "3 stars", "2 stars", "1 star"));
        scoreFilter.getSelectionModel().selectFirst();
        filters.getChildren().addAll(userFilter, scoreFilter);
        root.getChildren().add(filters);

        for (Review r : DummyDataService.getInstance().getAllReviews()) {
            HBox row = new HBox(12);
            row.getStyleClass().add("card");
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(12));

            VBox info = new VBox(4);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label stars = new Label("★".repeat(r.getRating()) + "☆".repeat(5 - r.getRating()) +
                    "  @" + r.getSellerUsername() + " by @" + r.getBuyerUsername());
            stars.setStyle("-fx-font-weight: bold;");
            Label comment = new Label(r.getComment());
            comment.setWrapText(true);
            comment.setStyle("-fx-text-fill: #5a5a7a;");
            info.getChildren().addAll(stars, comment);

            Button hide = new Button(r.isHidden() ? "Unhide" : "Hide");
            hide.getStyleClass().addAll("btn-outline", "btn-sm");
            hide.setOnAction(e -> {
                r.setHidden(!r.isHidden());
                showRatings();
            });
            row.getChildren().addAll(info, hide);
            root.getChildren().add(row);
        }
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    @FXML
    private void showNotifications() {
        setActive(btnNotifications, "Admin Notifications");
        contentPane.getChildren().clear();
        VBox root = new VBox(12);
        root.setPadding(new Insets(4));
        List<Notification> notifs = DummyDataService.getInstance().getNotificationsFor("admin");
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
                m.setStyle("-fx-text-fill: #5a5a7a;");
                Label meta = new Label(n.getCategoryLabel() + " · " +
                        n.getTimestamp().format(DateTimeFormatter.ofPattern("dd MMM HH:mm")));
                meta.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 11px;");
                item.getChildren().addAll(t, m, meta);
                root.getChildren().add(item);
            }
        }
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    @FXML
    private void showProfile() {
        setActive(btnProfile, "My Profile");
        contentPane.getChildren().clear();
        User user = SessionManager.getCurrentUser();
        VBox form = new VBox(12);
        form.setMaxWidth(400);
        form.getStyleClass().add("card");
        form.setPadding(new Insets(20));
        Label titleLbl = new Label("Admin Profile");
        titleLbl.getStyleClass().add("section-title");
        form.getChildren().add(titleLbl);

        TextField name = new TextField(user != null ? user.getFullName() : "");
        PasswordField pass = new PasswordField();
        pass.setPromptText("New password (optional)");
        Button save = new Button("Save");
        save.getStyleClass().add("btn-success");
        save.setOnAction(e -> new Alert(Alert.AlertType.INFORMATION, "Profile updated (demo).").showAndWait());
        form.getChildren().addAll(new Label("Full Name"), name, new Label("New Password"), pass, save);
        contentPane.getChildren().add(form);
    }

    @FXML
    private void logout() {
        SessionManager.logout();
        SceneManager.showWelcome();
    }
}
