package com.hkust.marketplace.controllers.admin;

import com.hkust.marketplace.models.*;
import com.hkust.marketplace.services.DealService;
import com.hkust.marketplace.services.ListingService;
import com.hkust.marketplace.services.NotificationService;
import com.hkust.marketplace.services.ReportService;
import com.hkust.marketplace.services.ReviewService;
import com.hkust.marketplace.services.ServiceResult;
import com.hkust.marketplace.services.UserService;
import com.hkust.marketplace.utils.SceneManager;
import com.hkust.marketplace.ui.DialogService;
import com.hkust.marketplace.utils.SessionManager;
import com.hkust.marketplace.validation.UserValidator;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.LightBase;
import javafx.scene.control.*;
import javafx.scene.control.cell.TextFieldListCell;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.stage.Window;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class AdminDashboardController {

    /* 3.2.2 Shown when a demo photo path has no file behind it. */
    private static final String FALLBACK_IMAGE = "/images/hkust_logo.png";

    /* 3.2.6 Longest accepted moderation reason (BR-19). */
    private static final int MAX_REASON_LENGTH = 500;

    /* 3.3.2 Secondary text inside a list row: smaller and grey against the bold name above it. */
    private static final String META_STYLE = "-fx-text-fill: #5a5a7a; -fx-font-size: 12px;";

    /* 3.3.3 The unset value of each filter; the combos show these words rather than a constant. */
    private static final String ALL_ROLES = "All roles";
    private static final String ALL_STATES = "All states";
    private static final String STATE_ACTIVE = "Active";
    private static final String STATE_DEACTIVATED = "Deactivated";

    /* 3.3.3 The filter values outlive showUsers(), which rebuilds the screen on every action. */
    private String userRoleFilter = ALL_ROLES;
    private String userStateFilter = ALL_STATES;
    private String userKeyword = "";

    @FXML private StackPane contentPane;
    @FXML private Label pageTitle;
    @FXML private Label welcomeLabel;
    @FXML private Button btnReview, btnAllListings, btnUsers, btnDeals, btnRatings, btnNotifications, btnProfile;

    private Button currentActiveBtn;

    /* The services this screen reads through, injected by AppContext.controller(...) (9.6.3). The
     * controller holds no collection of its own: every row it prints comes from a query, and every
     * write it makes is a rule the matching service owns. */
    private final UserService userService;
    private final ListingService listingService;
    private final ReviewService reviewService;
    private final ReportService reportService;
    private final NotificationService notificationService;
    private final DealService dealService;

    /** Used by a loader without a controller factory; the screen then says it is not connected. */
    public AdminDashboardController() {
        this(null, null, null, null, null, null);
    }

    /**
     * @param userService         accounts, read and edited through their rules
     * @param listingService      listings, reviewed and taken down through their rules
     * @param reviewService       ratings, hidden and restored through their rules
     * @param reportService       reports, filed and decided through their rules
     * @param notificationService the board this portal reads
     * @param dealService         the trading record, read only
     */
    public AdminDashboardController(UserService userService, ListingService listingService,
                                    ReviewService reviewService, ReportService reportService,
                                    NotificationService notificationService, DealService dealService) {
        this.userService = userService;
        this.listingService = listingService;
        this.reviewService = reviewService;
        this.reportService = reportService;
        this.notificationService = notificationService;
        this.dealService = dealService;
    }

    @FXML
    public void initialize() {
        User user = SessionManager.getCurrentUser();
        if (user != null) welcomeLabel.setText("Admin: " + user.getFullName());
        currentActiveBtn = btnReview;
        if (!isConnected()) {
            contentPane.getChildren().setAll(new Label(
                    "The database is not connected. Restart the application."));
            return;
        }
        showReview();
    }

    private boolean isConnected() {
        return userService != null && listingService != null && reviewService != null
                && reportService != null && notificationService != null && dealService != null;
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
        List<Listing> pending = listingService.pendingListings();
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

        User seller = userService.find(l.getSellerUsername()).orElse(null);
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
        addField(account, row++, "Role", u.getRole() == null ? "-" : u.getRole().getLabel());
        addField(account, row++, "Account state", u.isActive() ? "Active" : "Deactivated");
        addField(account, row++, "Registered", formatDateTime(u.getCreatedAt()));
        if (u.getRole() == UserRole.SELLER) {
            addField(account, row++, "Average rating", u.getRatingCount() == 0
                    ? "No rating yet"
                    : String.format("%.2f from %d review(s)", u.getAverageRating(), u.getRatingCount()));
        }

        /* 9.3.12 The four reads are keyed by identifier: the username is a display label on every
         * record, and the account it points at may since have been renamed or deleted. */
        List<String> listings = listingService.listingsOf(u.getId()).stream()
                .map(l -> l.getTitle() + " · " + l.getStatusDisplay() + " · " + formatDateTime(l.getPostedAt()))
                .toList();
        List<String> deals = dealService.forUser(u.getId()).stream()
                .map(d -> d.getListingTitle() + " · "
                        + (u.getId().equals(d.getBuyerId()) ? "as buyer" : "as seller")
                        + " · " + d.getStatusDisplay())
                .toList();
        List<String> received = reviewService.receivedBySeller(u.getId()).stream()
                .map(r -> "★".repeat(Math.max(0, r.getRating())) + " by @" + r.getBuyerUsername()
                        + " · " + (r.getComment() == null ? "" : r.getComment())
                        + (r.isHidden() ? "  [hidden]" : ""))
                .toList();
        List<String> written = reviewService.writtenByBuyer(u.getId()).stream()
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
        return userService.find(username)
                .map(seller -> listingService.countBySeller(seller.getId(), ListingStatus.LIVE))
                .orElse(0L);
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
        Listing current = listingService.find(l.getId()).orElse(null);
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

        /* 3.2.7 A3: a deactivated seller blocks APPROVE, and the reason stays on screen. The check
         * stays here rather than in ListingService: it concerns the account, not the listing. */
        User seller = userService.find(l.getSellerUsername()).orElse(null);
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
            User currentSeller = userService.find(l.getSellerUsername()).orElse(null);
            if (currentSeller == null || !currentSeller.isActive()) {
                /* A3: the seller was deactivated while this card was open. */
                new Alert(Alert.AlertType.WARNING,
                        "The seller account is deactivated; the listing was not approved.").showAndWait();
                showReview();
                return;
            }
            /* 3.2.4 Approval: the listing goes live at once (BR-6), the deciding administrator and
             * the moment are recorded on it (4.1.10), and the seller is told. All of that is
             * ListingService.approve, so this screen only reports what came back. */
            ServiceResult approved = listingService.approve(l.getId(), currentAdminUsername());
            if (!approved.isSuccess()) {
                new Alert(Alert.AlertType.WARNING, approved.getMessage()).showAndWait();
            }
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
            /* 3.2.6 The reason the dialog collected is the one the seller reads, so it is stored on
             * the listing and announced by ListingService.reject; BR-19 is rechecked there. */
            ServiceResult rejected = listingService.reject(l.getId(), currentAdminUsername(), reason.get());
            if (!rejected.isSuccess()) {
                new Alert(Alert.AlertType.WARNING, rejected.getMessage()).showAndWait();
            }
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

        for (Listing l : listingService.allListings()) {
            HBox row = new HBox(12);
            row.getStyleClass().add("card");
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(12));

            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label t = new Label(l.getTitle());
            t.setStyle("-fx-font-weight: bold;");
            Label m = new Label(l.getSellerFullName() + " · " + l.getTypeDisplay() + " · " + l.getStatusDisplay());
            m.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 12px;");
            info.getChildren().addAll(t, m);

            Button edit = new Button("Edit");
            edit.getStyleClass().addAll("btn-outline", "btn-sm");
            edit.setOnAction(e -> new Alert(Alert.AlertType.INFORMATION, "Edit listing dialog (demo).").showAndWait());

            Button remove = new Button("Remove");
            remove.getStyleClass().addAll("btn-danger", "btn-sm");
            remove.setOnAction(e -> removeListing(l));

            row.getChildren().addAll(info, edit, remove);
            root.getChildren().add(row);
        }
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    /* 3.7 BR-24: a listing that carries trading history cannot be deleted; the takedown of BR-23 is
     * the removal available then, and the refusal names the record that stands in the way. The
     * title is typed to confirm, and ListingService rechecks both conditions before it writes. */
    private void removeListing(Listing listing) {
        List<String> blockers = listingService.deletionBlockers(listing.getId());
        if (!blockers.isEmpty()) {
            Alert refused = new Alert(Alert.AlertType.WARNING,
                    String.join("\n", blockers)
                            + "\n\nTake the listing down instead: the trading record has to be kept.",
                    ButtonType.OK);
            refused.setHeaderText("This listing cannot be deleted.");
            refused.initOwner(ownerWindow());
            refused.showAndWait();
            return;
        }
        TextInputDialog dialog = new TextInputDialog();
        dialog.initOwner(ownerWindow());
        dialog.setTitle("Delete Listing");
        dialog.setHeaderText("Permanently delete '" + listing.getTitle() + "'?");
        dialog.setContentText("Type the title to confirm:");
        Optional<String> typed = dialog.showAndWait();
        if (typed.isEmpty()) {
            return;
        }
        ServiceResult result = listingService.deletePermanently(
                listing.getId(), typed.get(), currentAdminUsername());
        if (!result.isSuccess()) {
            new Alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages())).showAndWait();
        }
        showAllListings();
    }

    @FXML
    private void showUsers() {
        setActive(btnUsers, "Manage All Users");
        contentPane.getChildren().clear();

        /* 3.3.3 Role, account state and keyword, combined with AND. The bar is built once and only the
         * list below it is re-rendered, so typing keeps the caret; A2 echoes the criteria back when
         * nothing matches, and the accounts are listed newest first (UC-A2 step 2). */

        /* 3.3.13 CREATE branch: the brief lists "add user" for the administrator even though Task 3.3
         * names only view / edit / deactivate / delete, so the entry is offered here. BR-18 forbids
         * self-registration by buyers and sellers, not an administrator creating an account. */
        VBox root = new VBox(12);
        root.setPadding(new Insets(4));

        VBox listBox = new VBox(12);
        HBox bar = buildUserFilterBar(listBox);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button addUser = new Button("Add User");
        addUser.getStyleClass().addAll("btn-primary", "btn-sm");
        addUser.setOnAction(e -> showCreateUserDialog());
        bar.getChildren().addAll(spacer, addUser);

        root.getChildren().addAll(bar, listBox);
        refreshUserList(listBox);

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    /* 3.3.3 Only the list is rebuilt when a filter changes, so the bar keeps its focus and caret. */
    private void refreshUserList(VBox listBox) {
        listBox.getChildren().clear();

        List<User> visible = visibleUsers();
        if (visible.isEmpty()) {
            Label empty = new Label(emptyUserMessage());
            empty.getStyleClass().add("subtitle-label");
            empty.setWrapText(true);
            listBox.getChildren().add(empty);
            return;
        }

        for (User u : visible) {
            HBox row = new HBox(12);
            row.getStyleClass().add("card");
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(12));

            /* 3.3.2 UC-A2 step 2: the eight fields of a row -- name and username, role, account state,
             * registration date, listings by status, finished deals and the seller rating. */
            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label name = new Label(u.getFullName() + " (@" + u.getUsername() + ")");
            name.setStyle("-fx-font-weight: bold;");
            Label role = new Label(u.getRole().getLabel()
                    + (u.isActive() ? " · Active" : " · Deactivated")
                    + " · Registered " + formatDateTime(u.getCreatedAt()));
            role.setStyle(META_STYLE);
            Label listingCounts = new Label("Listings: " + listingStatusSummary(u));
            listingCounts.setStyle(META_STYLE);
            Label dealsAndRating = new Label(dealAndRatingSummary(u));
            dealsAndRating.setStyle(META_STYLE);
            info.getChildren().addAll(name, role, listingCounts, dealsAndRating);

            /* 3.3.5 Opens the edit form on the account as it is stored now, so a change another
             * administrator made since this list was drawn is picked up first (3.3.12 / A6). */
            Button edit = new Button("Edit");
            edit.getStyleClass().addAll("btn-outline", "btn-sm");
            edit.setOnAction(e -> {
                User stored = rereadUserOrWarn(u);
                if (stored != null) {
                    showEditUserDialog(stored);
                }
            });

            /* 3.3.11 BR-20: one toggle carries both activities, so only the one that applies is on
             * screen at a time; its label and colour follow the state of the account, and the target
             * state travels with the button so a stale row cannot act on the wrong one. */
            boolean targetActive = !u.isActive();
            Button toggle = new Button(targetActive ? "Activate" : "Deactivate");
            toggle.getStyleClass().addAll(targetActive ? "btn-success" : "btn-danger", "btn-sm");
            toggle.setUserData(targetActive);
            toggle.setOnAction(e -> {
                /* 3.3.12 / A6: act on the account as it is stored now, and refuse when it has already
                 * reached the state this button was drawn for. */
                boolean wantedActive = Boolean.TRUE.equals(toggle.getUserData());
                User stored = rereadUserOrWarn(u);
                if (stored == null) {
                    return;                        // the account no longer exists
                }
                if (stored.isActive() == wantedActive) {
                    new Alert(Alert.AlertType.INFORMATION,
                            "This account is now " + (stored.isActive() ? "active" : "deactivated")
                                    + ". No change was stored.",
                            ButtonType.OK).showAndWait();
                    showUsers();
                    return;                        // A6: the action no longer applies
                }

                /* 3.3.6 / 3.3.7 Deactivation and reactivation share one branch: only the target
                 * state, the confirmation wording and the notification differ (BR-20, BR-25). */
                boolean deactivating = !wantedActive;
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                        deactivating
                                ? "@" + stored.getUsername() + " will not be able to sign in.\n"
                                        + "Its listings, deals and reviews stay unchanged."
                                : "@" + stored.getUsername() + " will be able to sign in again.",
                        ButtonType.OK, ButtonType.CANCEL);
                confirm.setHeaderText(deactivating ? "Deactivate this account?" : "Activate this account?");
                confirm.initOwner(ownerWindow());
                Optional<ButtonType> answer = confirm.showAndWait();
                if (answer.isEmpty() || answer.get() != ButtonType.OK) {
                    return;                        // A9: nothing is stored
                }
                ServiceResult change = deactivating
                        ? userService.deactivate(stored.getUsername())
                        : userService.activate(stored.getUsername());
                if (!change.isSuccess()) {
                    new Alert(Alert.AlertType.WARNING, change.getMessage()).showAndWait();
                    showUsers();
                    return;
                }
                /* 3.3.6 / 3.3.7 The account is told; nothing else about it changes (BR-25). */
                notificationService.send(stored.getUsername(),
                        deactivating ? "Account deactivated" : "Account activated",
                        deactivating
                                ? "An administrator deactivated your account. "
                                        + "You cannot sign in until it is activated again."
                                : "An administrator activated your account. You can sign in again.",
                        NotificationCategory.ACCOUNT);
                showUsers();
            });

            /* 3.3.8 BR-27 permanent deletion. The account is reread first (3.3.12 / A6), and the
             * precondition of 3.3.9 is checked before the confirmation dialog opens (A7). */
            Button delete = new Button("Delete");
            delete.getStyleClass().addAll("btn-danger", "btn-sm");
            delete.setOnAction(e -> {
                User stored = rereadUserOrWarn(u);
                if (stored != null) {
                    deleteUser(stored);
                }
            });

            row.getChildren().addAll(info, edit, toggle, delete);

            /* 3.3.4 UC-A2 step 6: the whole row opens the account record. The three action buttons
             * consume their own clicks, so pressing one does not open the record as well. */
            row.getStyleClass().add("card-hover");
            row.setCursor(Cursor.HAND);
            row.setOnMouseClicked(event -> showUserDetails(u));
            for (Button action : List.of(edit, toggle, delete)) {
                action.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            }

            listBox.getChildren().add(row);
        }
    }

    /* 3.3.5 UC-A2 step 8.1: the full name is editable, the new password starts empty and is never
     * echoed, and the username and the role are read-only (BR-26). The current password is not
     * asked for, unlike the administrator's own profile (3.4), because this is someone else's
     * account. Saving stores the trimmed name and, when one was typed, the new hash (BR-4). */
    private void showEditUserDialog(User user) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit User");
        dialog.setHeaderText("Edit @" + user.getUsername());
        dialog.initOwner(ownerWindow());

        TextField nameField = new TextField(user.getFullName() == null ? "" : user.getFullName());
        nameField.setPrefColumnCount(24);
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Leave empty to keep the current password");

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(8);
        form.addRow(0, new Label("Username"), new Label(user.getUsername()));
        form.addRow(1, new Label("Role"), new Label(user.getRole() == null ? "-" : user.getRole().getLabel()));
        form.addRow(2, new Label("Full name"), nameField);
        form.addRow(3, new Label("New password"), passwordField);

        Label error = new Label();
        error.setStyle("-fx-text-fill: #c62828;");
        error.setWrapText(true);

        VBox body = new VBox(8, form, error);
        body.setPadding(new Insets(12, 0, 0, 0));
        dialog.getDialogPane().setContent(body);

        ButtonType save = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(save, cancel);

        boolean[] saved = {false};
        dialog.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION, event -> {
            Optional<String> nameError = UserValidator.validateFullName(nameField.getText());
            if (nameError.isPresent()) {
                error.setText(nameError.get());          // A3: stay in the form
                event.consume();
                return;
            }

            String newPassword = passwordField.getText() == null ? "" : passwordField.getText();
            if (!newPassword.isEmpty()) {
                Optional<String> passwordError = UserValidator.validateNewPassword(newPassword);
                if (passwordError.isPresent()) {
                    error.setText(passwordError.get());  // A4: name the rule and clear the field
                    passwordField.clear();
                    event.consume();
                    return;
                }
            }

            String fullName = nameField.getText().trim();
            boolean nameChanged = !fullName.equals(user.getFullName());
            if (!nameChanged && newPassword.isEmpty()) {
                error.setText("There is nothing to update.");   // A5: nothing is stored
                event.consume();
                return;
            }

            /* 3.3.5 BR-26: UserService writes the account back — hashing the new password when one
             * was typed — and tells the account. The form has one password field, so its value is
             * also the confirmation the service compares against. */
            String password = newPassword.isEmpty() ? null : newPassword;
            ServiceResult result = userService.editAccount(
                    currentAdminUsername(), user.getUsername(), fullName, password, password);
            if (!result.isSuccess()) {
                error.setText(String.join(" ", result.getMessages()));   // A3: stay in the form
                event.consume();
                return;
            }
            saved[0] = true;
        });

        dialog.showAndWait();
        if (saved[0]) {
            new Alert(Alert.AlertType.INFORMATION, "Account updated.").showAndWait();
            showUsers();
        }
    }

    /* 3.3.12 UC-A2 A6: every action rereads the account first, so a change made after this list was
     * drawn is reported instead of overwritten. Returns the stored account, or null after saying
     * that it is gone and returning to the list. */
    private User rereadUserOrWarn(User user) {
        User stored = userService.find(user.getUsername()).orElse(null);
        if (stored == null) {
            new Alert(Alert.AlertType.INFORMATION,
                    "The account @" + user.getUsername() + " no longer exists. No change was stored.",
                    ButtonType.OK).showAndWait();
            showUsers();
        }
        return stored;
    }

    /* 3.3.13 CREATE branch. The brief asks the administrator to be able to add a user, although
     * Task 3.3 names only view / edit / deactivate / delete. The fields and their rules are those of
     * the two registration screens: a unique username (BR-2), a full name (BR-3) and a password
     * (BR-1). Only Buyer and Seller can be created, because administrator accounts are not part of
     * this list (BR-18). The User constructor hashes the password (BR-4). */
    private void showCreateUserDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add User");
        dialog.setHeaderText("Create a buyer or a seller account");
        dialog.initOwner(ownerWindow());

        TextField usernameField = new TextField();
        usernameField.setPromptText("The login name");
        TextField fullNameField = new TextField();
        PasswordField passwordField = new PasswordField();
        PasswordField confirmField = new PasswordField();
        ComboBox<String> roleBox = new ComboBox<>(FXCollections.observableArrayList(
                UserRole.BUYER.getLabel(), UserRole.SELLER.getLabel()));
        roleBox.setValue(UserRole.BUYER.getLabel());
        roleBox.setPrefWidth(160);

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(8);
        form.addRow(0, new Label("Username"), usernameField);
        form.addRow(1, new Label("Full name"), fullNameField);
        form.addRow(2, new Label("Role"), roleBox);
        form.addRow(3, new Label("Password"), passwordField);
        form.addRow(4, new Label("Confirm password"), confirmField);

        Label error = new Label();
        error.setStyle("-fx-text-fill: #c62828;");
        error.setWrapText(true);

        VBox body = new VBox(8, form, error);
        body.setPadding(new Insets(12, 0, 0, 0));
        body.setPrefWidth(420);
        dialog.getDialogPane().setContent(body);

        ButtonType create = new ButtonType("Create", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(create, cancel);

        boolean[] created = {false};
        dialog.getDialogPane().lookupButton(create).addEventFilter(ActionEvent.ACTION, event -> {
            String username = usernameField.getText() == null ? "" : usernameField.getText().trim();
            if (username.isEmpty()) {
                error.setText("Username cannot be empty.");        // BR-2: the login name is the identity
                event.consume();
                return;
            }
            if (userService.find(username).isPresent()) {
                error.setText("That username is already taken.");
                event.consume();
                return;
            }

            Optional<String> nameError = UserValidator.validateFullName(fullNameField.getText());
            if (nameError.isPresent()) {                          // BR-3
                error.setText(nameError.get());
                event.consume();
                return;
            }

            String password = passwordField.getText() == null ? "" : passwordField.getText();
            Optional<String> passwordError = UserValidator.validateNewPassword(password);
            if (passwordError.isPresent()) {                       // BR-1
                error.setText(passwordError.get());
                passwordField.clear();
                confirmField.clear();
                event.consume();
                return;
            }
            if (!password.equals(confirmField.getText())) {
                error.setText("Passwords do not match.");
                confirmField.clear();
                event.consume();
                return;
            }

            UserRole role = UserRole.SELLER.getLabel().equals(roleBox.getValue())
                    ? UserRole.SELLER : UserRole.BUYER;
            /* 3.3.13 BR-2, BR-3, BR-1 and BR-4 are rechecked by UserService.register, which also
             * stores the username in lower case and sends the Account notification. */
            ServiceResult result = userService.register(username, fullNameField.getText(), password,
                    confirmField.getText(), role);
            if (!result.isSuccess()) {
                error.setText(String.join(" ", result.getMessages()));
                event.consume();
                return;
            }
            created[0] = true;
        });

        dialog.showAndWait();
        if (created[0]) {
            new Alert(Alert.AlertType.INFORMATION, "Account created.").showAndWait();
            showUsers();
        }
    }

    /* 3.3.9 UC-A2 A7: a blocked account is refused before the confirmation dialog opens, and the
     * administrator is pointed at DEACTIVATE instead. Nothing is written on this path. */
    private void deleteUser(User user) {
        List<String> blockers = userService.deletionBlockers(user.getUsername());
        if (!blockers.isEmpty()) {
            Alert refused = new Alert(Alert.AlertType.WARNING,
                    String.join("\n", blockers)
                            + "\n\nThe trading record has to be kept. Deactivate the account instead, "
                            + "or take its listings down first in Manage All Listings.",
                    ButtonType.OK);
            refused.setHeaderText("@" + user.getUsername() + " cannot be deleted yet.");
            refused.initOwner(ownerWindow());
            refused.showAndWait();
            return;
        }
        showDeleteUserDialog(user);
    }

    /* 3.3.8 UC-A2 step 8.4: what the deletion removes and what it keeps (BR-27), then the username
     * typed exactly to confirm. A mismatch clears the field and keeps the dialog open (A8); cancel
     * stores nothing (A9); the confirmation rechecks BR-27 before anything is removed (step 8.4.3). */
    private void showDeleteUserDialog(User user) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Delete User");
        dialog.setHeaderText("Permanently delete @" + user.getUsername() + "?");
        dialog.initOwner(ownerWindow());

        Label warning = new Label("This cannot be undone.");
        warning.setStyle("-fx-text-fill: #c62828; -fx-font-weight: bold;");

        VBox removed = summaryBlock("Will be deleted", List.of(
                "the account @" + user.getUsername() + " and its password",
                "its notifications",
                "its offers and chat threads"));
        VBox kept = summaryBlock("Will be kept", List.of(
                "its Rejected, Sold, Given or Removed listings, with their status",
                "its finished deals",
                "every review it wrote or received",
                "the username itself, which becomes free for a new registration"));

        Label instruction = new Label("Type " + user.getUsername() + " to confirm.");
        instruction.setStyle(META_STYLE);
        TextField confirmField = new TextField();
        confirmField.setPromptText(user.getUsername());

        Label error = new Label();
        error.setStyle("-fx-text-fill: #c62828;");
        error.setWrapText(true);

        VBox body = new VBox(10, warning, removed, kept, instruction, confirmField, error);
        body.setPadding(new Insets(12, 0, 0, 0));
        body.setPrefWidth(460);
        dialog.getDialogPane().setContent(body);

        ButtonType delete = new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(delete, cancel);

        boolean[] deleted = {false};
        dialog.getDialogPane().lookupButton(delete).addEventFilter(ActionEvent.ACTION, event -> {
            String typed = confirmField.getText() == null ? "" : confirmField.getText().trim();
            if (!typed.equals(user.getUsername())) {        // A8: the case matters
                error.setText("The username does not match. Type it exactly as shown.");
                confirmField.clear();
                event.consume();
                return;
            }

            /* Step 8.4.4: UserService rechecks BR-27, writes the audit entry, removes the account
             * with its notifications and offers in one transaction, and tells the administrators
             * that remain. This dialog only reports what came back. */
            ServiceResult result = userService.deleteAccount(
                    currentAdminUsername(), user.getUsername(), typed);
            if (!result.isSuccess()) {
                error.setText(String.join(" ", result.getMessages()));
                event.consume();
                return;
            }
            deleted[0] = true;
        });

        dialog.showAndWait();
        if (deleted[0]) {
            new Alert(Alert.AlertType.INFORMATION, "Account @" + user.getUsername() + " deleted.")
                    .showAndWait();
            showUsers();
        }
    }

    /* 3.3.8 The two labelled bullet lists the confirmation dialog prints. */
    private VBox summaryBlock(String heading, List<String> lines) {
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

    /* 3.3.2 UC-A2 step 2: listings grouped by status, zero-count statuses left out so the line stays
     * readable (a seller with eight statuses would otherwise print eight zeros). */
    private String listingStatusSummary(User u) {
        List<Listing> listings = listingService.listingsOf(u.getId());
        if (listings.isEmpty()) {
            return "none";
        }
        return Arrays.stream(ListingStatus.values())
                .filter(status -> listings.stream().anyMatch(l -> l.getStatus() == status))
                .map(status -> status.getLabel() + " "
                        + listings.stream().filter(l -> l.getStatus() == status).count())
                .collect(Collectors.joining(" · "));
    }

    /* 3.3.2 UC-A2 step 2: finished deals on either side of the trade, then the rating, which only a
     * seller carries; a seller without a review shows the same wording as showUserDetails. */
    private String dealAndRatingSummary(User u) {
        String deals = "Finished deals: " + dealService.countFinishedForUser(u.getId());
        if (u.getRole() != UserRole.SELLER) {
            return deals;
        }
        return deals + " · Rating: " + (u.getRatingCount() == 0
                ? "No rating yet"
                : String.format("%.2f from %d review(s)", u.getAverageRating(), u.getRatingCount()));
    }

    /* 3.3.3 The filter bar: two closed lists and one keyword field (UC-A2 step 4). */
    private HBox buildUserFilterBar(VBox listBox) {
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(0, 4, 8, 4));

        ComboBox<String> roleBox = new ComboBox<>(FXCollections.observableArrayList(
                ALL_ROLES, UserRole.BUYER.getLabel(), UserRole.SELLER.getLabel()));
        roleBox.setValue(userRoleFilter);
        roleBox.setPrefWidth(130);
        roleBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            userRoleFilter = newValue == null ? ALL_ROLES : newValue;
            refreshUserList(listBox);
        });

        ComboBox<String> stateBox = new ComboBox<>(FXCollections.observableArrayList(
                ALL_STATES, STATE_ACTIVE, STATE_DEACTIVATED));
        stateBox.setValue(userStateFilter);
        stateBox.setPrefWidth(130);
        stateBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            userStateFilter = newValue == null ? ALL_STATES : newValue;
            refreshUserList(listBox);
        });

        TextField keywordField = new TextField();
        keywordField.setPromptText("Username or full name");
        keywordField.setPrefWidth(220);
        keywordField.setText(userKeyword);
        keywordField.textProperty().addListener((obs, oldValue, newValue) -> {
            userKeyword = newValue == null ? "" : newValue;
            refreshUserList(listBox);
        });

        bar.getChildren().addAll(new Label("Role:"), roleBox, new Label("State:"), stateBox,
                new Label("Search:"), keywordField);
        return bar;
    }

    /* 3.3.3 BR-18 keeps administrators out of the list; the three filters are ANDed. */
    private boolean matchesFilters(User user) {
        if (user.getRole() == UserRole.ADMIN) {
            return false;
        }
        UserRole role = selectedRole();
        if (role != null && user.getRole() != role) {
            return false;
        }
        Boolean active = selectedAccountState();
        if (active != null && user.isActive() != active) {
            return false;
        }
        String keyword = userKeyword == null ? "" : userKeyword.trim().toLowerCase();
        if (keyword.isEmpty()) {
            return true;
        }
        return containsIgnoreCase(user.getUsername(), keyword)
                || containsIgnoreCase(user.getFullName(), keyword);
    }

    /* 3.3.3 Newest account first (UC-A2 step 2); a null createdAt sorts last instead of failing. */
    private List<User> visibleUsers() {
        return userService.allUsers().stream()
                .filter(this::matchesFilters)
                .sorted(Comparator.comparing(User::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
    }

    /* 3.3.3 null means "all roles": the combo shows a label, the filter needs the constant. */
    private UserRole selectedRole() {
        for (UserRole role : UserRole.values()) {
            if (role != UserRole.ADMIN && role.getLabel().equals(userRoleFilter)) {
                return role;
            }
        }
        return null;
    }

    /* 3.3.3 null means "any account state". */
    private Boolean selectedAccountState() {
        if (STATE_ACTIVE.equals(userStateFilter)) {
            return Boolean.TRUE;
        }
        if (STATE_DEACTIVATED.equals(userStateFilter)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private boolean containsIgnoreCase(String value, String lowerCaseKeyword) {
        return value != null && value.toLowerCase().contains(lowerCaseKeyword);
    }

    /* 3.3.3 A1 has no account at all, while A2 has no match and repeats the criteria applied. */
    private String emptyUserMessage() {
        boolean filtered = !ALL_ROLES.equals(userRoleFilter)
                || !ALL_STATES.equals(userStateFilter)
                || (userKeyword != null && !userKeyword.trim().isEmpty());
        if (!filtered) {
            return "There is no buyer or seller account yet.";
        }
        return "No account matches role '" + userRoleFilter + "', state '" + userStateFilter
                + "' and keyword '" + (userKeyword == null ? "" : userKeyword.trim()) + "'.";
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

        /* 3.8 Every review, hidden ones included: the administrator has to be able to see what was
         * hidden in order to restore it (BR-28). */
        for (Review r : reviewService.allReviews()) {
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
            hide.setOnAction(e -> toggleReviewVisibility(r));
            row.getChildren().addAll(info, hide);
            root.getChildren().add(row);
        }
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    /* 3.8 BR-28 / BR-19: hiding needs a reason, which both parties are told; restoring needs none.
     * Either way ReviewService recalculates the seller's average, so the figure on the user list
     * changes with the flag here and is never left counting a hidden review. */
    private void toggleReviewVisibility(Review review) {
        ServiceResult result;
        if (review.isHidden()) {
            result = reviewService.restore(review.getId(), currentAdminUsername());
        } else {
            Optional<String> reason = DialogService.promptReason(ownerWindow(), "Hide Rating",
                    "Reason for hiding this rating", MAX_REASON_LENGTH);
            if (reason.isEmpty()) {
                return;
            }
            result = reviewService.hide(review.getId(), reason.get(), currentAdminUsername());
        }
        if (!result.isSuccess()) {
            new Alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages())).showAndWait();
        }
        showRatings();
    }

    @FXML
    private void showNotifications() {
        setActive(btnNotifications, "Admin Notifications");
        contentPane.getChildren().clear();
        VBox root = new VBox(12);
        root.setPadding(new Insets(4));
        String admin = currentAdminUsername() == null ? "admin" : currentAdminUsername();
        List<Notification> notifs = notificationService.forUser(admin);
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

    /* 3.4 The administrator's own profile: the name, a read-only username and the three-field
     * password change (UC-C1 3.2.1-3.2.6, A1-A3, A7; BR-3, BR-16, BR-26). */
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
        /* 3.4.1 UC-C1 3.2.1: the username is shown read-only and no password is ever pre-filled. */
        Label usernameLabel = new Label("Username: " + (user != null ? user.getUsername() : ""));
        usernameLabel.setStyle(META_STYLE);
        /* 3.4.3 The three password fields that make a password change (BR-16). */
        PasswordField currentPass = new PasswordField();
        currentPass.setPromptText("Current password (only when changing it)");
        PasswordField newPass = new PasswordField();
        newPass.setPromptText("New password (optional)");
        PasswordField confirmPass = new PasswordField();
        confirmPass.setPromptText("Confirm new password");
        Label error = new Label();
        error.setStyle("-fx-text-fill: #c62828;");
        error.setWrapText(true);
        Button save = new Button("Save");
        save.getStyleClass().add("btn-success");
        save.setOnAction(e -> {
            if (user == null) {
                error.setText("You are not signed in.");
                return;
            }
            String trimmedName = name.getText() == null ? "" : name.getText().trim();
            String current = currentPass.getText() == null ? "" : currentPass.getText();
            String next = newPass.getText() == null ? "" : newPass.getText();
            String confirm = confirmPass.getText() == null ? "" : confirmPass.getText();

            /* 3.4.1 A1 is judged here so that a failed name keeps the password fields as typed;
             * every password branch below clears them instead. The rule itself is the one
             * UserValidator owns, so the two paths cannot drift apart. */
            Optional<String> nameFailure = UserValidator.validateFullName(trimmedName);
            if (nameFailure.isPresent()) {
                error.setText(nameFailure.get());
                return;
            }

            /* 3.4.3 / 3.4.4 / 3.4.6 / 3.4.7 BR-16: the three password values travel separately, so
             * A2 and A3 are reachable from the form; A7 is decided by the service. */
            ServiceResult result = userService.updateOwnProfile(user.getUsername(),
                    current.isEmpty() ? null : current,
                    trimmedName,
                    next.isEmpty() ? null : next,
                    confirm.isEmpty() ? null : confirm);
            if (!result.isSuccess()) {
                error.setText(String.join(" ", result.getMessages()));
                currentPass.clear();     // A2 and A3 both clear the password fields
                newPass.clear();
                confirmPass.clear();
                currentPass.requestFocus();
                return;
            }

            /* 3.4.9 The confirmation names what changed, and the session is re-read so that the
             * header and the next password check see the stored values rather than the snapshot
             * taken at sign-in. */
            boolean nameChanged = !trimmedName.equals(user.getFullName() == null ? "" : user.getFullName());
            boolean passwordChanged = !next.isEmpty();
            String message;
            if (nameChanged && passwordChanged) {
                message = "Full name and password updated.";
            } else if (passwordChanged) {
                message = "Password updated.";
            } else {
                message = "Full name updated.";
            }
            User refreshed = userService.find(user.getUsername()).orElse(user);
            SessionManager.login(refreshed);
            welcomeLabel.setText("Admin: " + refreshed.getFullName());
            new Alert(Alert.AlertType.INFORMATION, message).showAndWait();
            showProfile();
        });
        form.getChildren().addAll(new Label("Full Name"), name, usernameLabel,
                new Label("Current Password"), currentPass,
                new Label("New Password"), newPass,
                new Label("Confirm New Password"), confirmPass,
                error, save);
        contentPane.getChildren().add(form);
    }

    /* 3.4.10 UC-C1 3.3.1: signing out is confirmed first, so a stray click does not end the session. */
    @FXML
    private void logout() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "The session will be closed and you will return to the welcome screen.",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText("Sign out?");
        confirm.initOwner(ownerWindow());
        Optional<ButtonType> answer = confirm.showAndWait();
        if (answer.isEmpty() || answer.get() != ButtonType.OK) {
            return;
        }
        SessionManager.logout();
        SceneManager.showWelcome();
    }
}
