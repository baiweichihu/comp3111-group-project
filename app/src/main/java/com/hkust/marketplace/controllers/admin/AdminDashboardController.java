package com.hkust.marketplace.controllers.admin;

import com.hkust.marketplace.models.*;
import com.hkust.marketplace.services.DealService;
import com.hkust.marketplace.services.ListingService;
import com.hkust.marketplace.services.NotificationService;
import com.hkust.marketplace.services.PhotoStore;
import com.hkust.marketplace.services.PhotoStoreException;
import com.hkust.marketplace.services.ReportService;
import com.hkust.marketplace.services.ReviewService;
import com.hkust.marketplace.services.ServiceResult;
import com.hkust.marketplace.services.UserService;
import com.hkust.marketplace.utils.AdminGuard;
import com.hkust.marketplace.utils.DealCsv;
import com.hkust.marketplace.utils.SceneManager;
import com.hkust.marketplace.ui.DialogService;
import com.hkust.marketplace.utils.SessionManager;
import com.hkust.marketplace.validation.ListingValidator;
import com.hkust.marketplace.validation.UserValidator;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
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

    /* 3.7.3 The listing filter values outlive showAllListings(), which rebuilds the screen after
     * every action; a blank seller or keyword means "any". */
    private static final String ALL_LISTING_STATUSES = "All statuses";
    private static final String ALL_LISTING_TYPES = "All types";
    private static final String ALL_LISTING_CATEGORIES = "All categories";

    private String listingStatusFilter = ALL_LISTING_STATUSES;
    private String listingTypeFilter = ALL_LISTING_TYPES;
    private String listingCategoryFilter = ALL_LISTING_CATEGORIES;
    private String listingSellerFilter = "";
    private String listingKeyword = "";

    /* 3.5.3 The seven filters of the record, kept as fields so that a change redraws the rows only and the
     * caret in the keyword box stays where it was (the shape 3.7.3 uses). A null date means that end of
     * the range is open; neither date starts with a default, or A1 of 3.5.4 could never be reached. */
    private static final String ALL_DEAL_TYPES = "All types";
    private static final String ALL_DEAL_STATUSES = "All statuses";

    private String dealTypeFilter = ALL_DEAL_TYPES;
    private String dealStatusFilter = ALL_DEAL_STATUSES;
    private String dealBuyerFilter = "";
    private String dealSellerFilter = "";
    private String dealKeyword = "";
    private LocalDate dealFrom;
    private LocalDate dealTo;

    /* 3.5.1 The rows of the All Deals Record. The table is built once and this list is what changes,
     * so a change of filter keeps the scroll position and the selected row. */
    private final ObservableList<Deal> dealRows = FXCollections.observableArrayList();

    /* 3.6.1 The chosen category survives the rebuild that every mark-read triggers; the constant
     * itself means "no filter". Stored as text, the same shape as userRoleFilter above. */
    private static final String ALL_NOTIFICATION_CATEGORIES = "All categories";
    private String notificationCategoryFilter = ALL_NOTIFICATION_CATEGORIES;

    /* 3.8.2 The four filters of the rating list, kept as fields for the reason 3.5.3 gives: a change
     * redraws the rows only, so the caret stays in the username box. A null date means that end of
     * the range is open. */
    private static final String ALL_RATING_SCORES = "All scores";

    private String ratingSellerFilter = "";
    private String ratingBuyerFilter = "";
    private String ratingScoreFilter = ALL_RATING_SCORES;
    private LocalDate ratingFromFilter;
    private LocalDate ratingToFilter;

    @FXML private StackPane contentPane;
    @FXML private Label pageTitle;
    @FXML private Label welcomeLabel;
    @FXML private Button btnReview, btnAllListings, btnUsers, btnDeals, btnRatings, btnNotifications,
            btnReports, btnProfile;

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

    /* 2.2.4 The screen is for an administrator only. The guard runs before anything is built, and a
     * refused visit leaves for the sign-in page after this method returns: a modal dialog cannot be
     * shown while the loader is still filling the page in, and switching scenes from here would
     * replace the tree being loaded. */
    @FXML
    public void initialize() {
        currentActiveBtn = btnReview;
        if (!isConnected()) {
            contentPane.getChildren().setAll(new Label(
                    "The database is not connected. Restart the application."));
            return;
        }
        Optional<String> denied = AdminGuard.denial(userService::find);
        if (denied.isPresent()) {
            SessionManager.logout();
            contentPane.getChildren().setAll(new Label(denied.get()));
            Platform.runLater(SceneManager::showAdminLogin);
            return;
        }
        welcomeLabel.setText("Admin: " + SessionManager.getCurrentUser().getFullName());
        /* 3.9.8 The badge is filled from the database here, so it is right before the queue is ever
         * opened. */
        refreshReportBadge();
        /* 3.6.6 The unread badge is filled here for the same reason, so the count is right before
         * the board itself is ever opened. */
        refreshNotificationBadge();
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
        if (file.isFile()) {
            return toUrl(file);
        }
        return storedPhotoUrl(src);
    }

    /* 9.11.1 A value in listing_photos.path is relative to the photo root, not to the directory the
     * application runs from, so the plain file lookup above cannot find it. */
    private URL storedPhotoUrl(String src) {
        try {
            Path stored = PhotoStore.resolve(src);
            if (stored == null || !Files.isRegularFile(stored)) {
                return null;
            }
            return stored.toUri().toURL();
        } catch (PhotoStoreException | MalformedURLException notAStoredPhoto) {
            return null;
        }
    }

    private URL toUrl(File file) {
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

    /* 3.7.6 / 3.7.11 One photo slot: a path already stored, or a file chosen but not copied yet.
     * Nothing touches the disk until the dialog is saved, so closing it leaves the stored set alone. */
    private static final class PhotoSlot {

        private final String storedPath;
        private final File chosen;

        private PhotoSlot(String storedPath, File chosen) {
            this.storedPath = chosen == null ? storedPath : null;
            this.chosen = chosen;
        }

        private String previewSource() {
            return chosen == null ? storedPath : chosen.getAbsolutePath();
        }
    }

    /* The editor shared by the edit dialog and the create-on-behalf dialog: up to six slots, each one
     * replaced or dropped, and the ordered paths it returns become positions 0..n-1. */
    private final class PhotoEditor {

        private final List<String> original = new ArrayList<>();
        private final List<PhotoSlot> slots = new ArrayList<>();
        private final HBox strip = new HBox(8);
        private final VBox box = new VBox(6);
        private final Button add = new Button("+ Add photo");

        private PhotoEditor(List<String> storedPaths) {
            if (storedPaths != null) {
                for (String path : storedPaths) {
                    if (path != null && !path.isBlank()) {
                        original.add(path);
                        slots.add(new PhotoSlot(path, null));
                    }
                }
            }
            strip.setAlignment(Pos.CENTER_LEFT);
            add.getStyleClass().addAll("btn-outline", "btn-sm");
            add.setOnAction(e -> choosePhoto(-1));

            Label hint = new Label("Up to " + ListingValidator.MAX_PHOTOS
                    + " photos: jpg, jpeg, png or webp, 5 MB each.");
            hint.setStyle(META_STYLE);
            hint.setWrapText(true);

            box.getChildren().addAll(strip, add, hint);
            rebuild();
        }

        private VBox node() {
            return box;
        }

        private int size() {
            return slots.size();
        }

        /* Copies the chosen files and returns the paths to store, position by position. Positions
         * move up when a slot is dropped, so a stored file is copied from its old slot into the new
         * one; processing in ascending order keeps every source ahead of the slot being written. */
        private List<String> apply(String listingId) {
            List<String> stored = new ArrayList<>();
            for (int position = 0; position < slots.size(); position++) {
                PhotoSlot slot = slots.get(position);
                if (slot.chosen != null) {
                    stored.add(PhotoStore.save(slot.chosen, listingId, position));
                } else if (original.indexOf(slot.storedPath) == position) {
                    stored.add(slot.storedPath);
                } else {
                    Path source = PhotoStore.resolve(slot.storedPath);
                    stored.add(PhotoStore.save(source.toFile(), listingId, position));
                }
            }
            for (int position = slots.size(); position < original.size(); position++) {
                PhotoStore.delete(original.get(position));
            }
            return stored;
        }

        private void choosePhoto(int replaceAt) {
            File chosen = chooseImageFile();
            if (chosen == null) {
                return;
            }
            if (replaceAt < 0) {
                slots.add(new PhotoSlot(null, chosen));
            } else {
                slots.set(replaceAt, new PhotoSlot(null, chosen));
            }
            rebuild();
        }

        private void rebuild() {
            strip.getChildren().clear();
            if (slots.isEmpty()) {
                Label none = new Label("No photos yet.");
                none.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 12px;");
                strip.getChildren().add(none);
            }
            for (int position = 0; position < slots.size(); position++) {
                strip.getChildren().add(slotView(position));
            }
            add.setDisable(slots.size() >= ListingValidator.MAX_PHOTOS);
        }

        private VBox slotView(int position) {
            ImageView view = new ImageView(loadImage(slots.get(position).previewSource()));
            view.setFitWidth(80);
            view.setFitHeight(80);
            view.setPreserveRatio(true);

            Button replace = new Button("Replace");
            replace.getStyleClass().addAll("btn-outline", "btn-sm");
            replace.setMaxWidth(Double.MAX_VALUE);
            replace.setOnAction(e -> choosePhoto(position));

            Button remove = new Button("Remove");
            remove.getStyleClass().addAll("btn-danger", "btn-sm");
            remove.setMaxWidth(Double.MAX_VALUE);
            remove.setOnAction(e -> {
                slots.remove(position);
                rebuild();
            });

            VBox slot = new VBox(4, view, replace, remove);
            slot.setAlignment(Pos.TOP_CENTER);
            slot.setPrefWidth(80);
            return slot;
        }
    }

    private File chooseImageFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a photo");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Images", "*.jpg", "*.jpeg", "*.png", "*.webp"),
                new FileChooser.ExtensionFilter("All files", "*.*"));
        return chooser.showOpenDialog(ownerWindow());
    }

    /* A placeholder of the right length: the six-photo cap is judged before any file is copied. */
    private List<String> plannedPhotos(int count) {
        List<String> planned = new ArrayList<>();
        for (int position = 0; position < count; position++) {
            planned.add("");
        }
        return planned;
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

    /* 3.7 Manage All Listings (UC-A1): five filters over the whole collection (3.7.3), a row per
     * listing with four actions (3.7.2, 3.7.5), details that count the visit before reading the row
     * back (3.7.4), an edit that keeps the stored state (3.7.6), a removal that asks for a reason
     * (3.7.7), and a form that creates a listing for any seller, deactivated ones included
     * (3.7.11, 3.7.12). An empty result and an empty system are two different messages (A1, A2).
     * The bar is built once and only the list below it is redrawn, so typing keeps the caret. */
    @FXML
    private void showAllListings() {
        setActive(btnAllListings, "Manage All Listings");
        contentPane.getChildren().clear();

        VBox root = new VBox(12);
        root.setPadding(new Insets(4));

        VBox listBox = new VBox(12);
        HBox bar = buildListingFilterBar(listBox);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        /* 3.7.11 / 3.7.12 The entry an administrator writes on a seller's behalf. */
        Button addBtn = new Button("+ Add Listing (on behalf of seller)");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setOnAction(e -> showCreateListingOnBehalfDialog());
        bar.getChildren().addAll(spacer, addBtn);

        root.getChildren().addAll(bar, listBox);
        refreshListingList(listBox);

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);
    }

    /* 3.7.3 The bar is built once and only the list below it is rebuilt, so the keyword field keeps
     * its caret. The three drop-downs name their unset value, the two text fields leave it empty. */
    private HBox buildListingFilterBar(VBox listBox) {
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(0, 4, 8, 4));

        ComboBox<String> statusBox = new ComboBox<>(FXCollections.observableArrayList(statusOptions()));
        statusBox.setValue(listingStatusFilter);
        statusBox.setPrefWidth(150);
        statusBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            listingStatusFilter = newValue == null ? ALL_LISTING_STATUSES : newValue;
            refreshListingList(listBox);
        });

        ComboBox<String> typeBox = new ComboBox<>(FXCollections.observableArrayList(typeOptions()));
        typeBox.setValue(listingTypeFilter);
        typeBox.setPrefWidth(120);
        typeBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            listingTypeFilter = newValue == null ? ALL_LISTING_TYPES : newValue;
            refreshListingList(listBox);
        });

        ComboBox<String> categoryBox = new ComboBox<>(FXCollections.observableArrayList(categoryOptions()));
        categoryBox.setValue(listingCategoryFilter);
        categoryBox.setPrefWidth(150);
        categoryBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            listingCategoryFilter = newValue == null ? ALL_LISTING_CATEGORIES : newValue;
            refreshListingList(listBox);
        });

        TextField sellerField = new TextField();
        sellerField.setPromptText("Seller username");
        sellerField.setPrefWidth(150);
        sellerField.setText(listingSellerFilter);
        sellerField.textProperty().addListener((obs, oldValue, newValue) -> {
            listingSellerFilter = newValue == null ? "" : newValue;
            refreshListingList(listBox);
        });

        TextField keywordField = new TextField();
        keywordField.setPromptText("Title or description");
        keywordField.setPrefWidth(200);
        keywordField.setText(listingKeyword);
        keywordField.textProperty().addListener((obs, oldValue, newValue) -> {
            listingKeyword = newValue == null ? "" : newValue;
            refreshListingList(listBox);
        });

        bar.getChildren().addAll(new Label("Status:"), statusBox, new Label("Type:"), typeBox,
                new Label("Category:"), categoryBox, new Label("Seller:"), sellerField,
                new Label("Search:"), keywordField);
        return bar;
    }

    private List<String> statusOptions() {
        List<String> options = new ArrayList<>();
        options.add(ALL_LISTING_STATUSES);
        for (ListingStatus status : ListingStatus.values()) {
            options.add(status.getLabel());
        }
        return options;
    }

    private List<String> typeOptions() {
        List<String> options = new ArrayList<>();
        options.add(ALL_LISTING_TYPES);
        for (ListingType type : ListingType.values()) {
            options.add(type.getLabel());
        }
        return options;
    }

    private List<String> categoryOptions() {
        List<String> options = new ArrayList<>();
        options.add(ALL_LISTING_CATEGORIES);
        options.addAll(ReferenceData.CATEGORIES);
        return options;
    }

    /* 3.7.3 Only the list is rebuilt when a filter changes. A seller name that no account carries
     * filters everything out, which is the same empty result a keyword can produce (A2). */
    private void refreshListingList(VBox listBox) {
        listBox.getChildren().clear();

        List<Listing> visible = visibleListings();
        if (visible.isEmpty()) {
            Label empty = new Label(emptyListingMessage());
            empty.getStyleClass().add("subtitle-label");
            empty.setWrapText(true);
            listBox.getChildren().add(empty);
            return;
        }
        for (Listing l : visible) {
            listBox.getChildren().add(listingRow(l));
        }
    }

    private List<Listing> visibleListings() {
        String seller = listingSellerFilter == null ? "" : listingSellerFilter.trim();
        String sellerId = null;
        if (!seller.isEmpty()) {
            sellerId = userService.find(seller).map(User::getId).orElse("");
            if (sellerId.isEmpty()) {
                return List.of();
            }
        }
        String keyword = listingKeyword == null || listingKeyword.isBlank() ? null : listingKeyword;
        return listingService.filtered(selectedListingStatus(), selectedListingType(),
                selectedListingCategory(), sellerId, keyword);
    }

    private ListingStatus selectedListingStatus() {
        return Arrays.stream(ListingStatus.values())
                .filter(status -> status.getLabel().equals(listingStatusFilter))
                .findFirst().orElse(null);
    }

    private ListingType selectedListingType() {
        return Arrays.stream(ListingType.values())
                .filter(type -> type.getLabel().equals(listingTypeFilter))
                .findFirst().orElse(null);
    }

    private String selectedListingCategory() {
        return ALL_LISTING_CATEGORIES.equals(listingCategoryFilter) ? null : listingCategoryFilter;
    }

    /* 3.7.3 A1 and A2 are different sentences: nothing in the system, or nothing under the filters.
     * Whether a filter is set is read from the fields, so the empty screen costs no extra query. */
    private String emptyListingMessage() {
        boolean filtered = selectedListingStatus() != null || selectedListingType() != null
                || selectedListingCategory() != null
                || (listingSellerFilter != null && !listingSellerFilter.isBlank())
                || (listingKeyword != null && !listingKeyword.isBlank());
        if (!filtered) {
            return "No listings in the system yet.";
        }
        return "No listing matches these filters — status: " + listingStatusFilter
                + ", type: " + listingTypeFilter + ", category: " + listingCategoryFilter
                + ", seller: " + (listingSellerFilter.isBlank() ? "any" : listingSellerFilter)
                + ", search: " + (listingKeyword.isBlank() ? "any" : listingKeyword) + ".";
    }

    /* 3.7.2 UC-A1 step 4.2.1: every field of a row, and the four actions of 3.7.5. */
    private HBox listingRow(Listing l) {
        HBox row = new HBox(12);
        row.getStyleClass().add("card");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(12));

        VBox info = new VBox(3);
        HBox.setHgrow(info, Priority.ALWAYS);
        Label title = new Label(l.getTitle());
        title.setStyle("-fx-font-weight: bold;");
        Label owner = new Label("@" + l.getSellerUsername() + " · " + l.getSellerFullName()
                + " · " + l.getCategory());
        owner.setStyle(META_STYLE);
        Label price = new Label(l.getPriceDisplay()
                + (l.getLendingDays() == null ? "" : " · " + l.getLendingDays() + " day(s) lending")
                + " · " + l.getMeetupLocation());
        price.setStyle(META_STYLE);
        Label state = new Label(l.getStatusDisplay() + " · posted " + formatDateTime(l.getPostedAt())
                + " · " + l.getViewCount() + " view(s)");
        state.setStyle(META_STYLE);
        info.getChildren().addAll(title, owner, price, state);

        Button details = new Button("Details");
        details.getStyleClass().addAll("btn-outline", "btn-sm");
        details.setOnAction(e -> showListingDetails(l));

        Button edit = new Button("Edit");
        edit.getStyleClass().addAll("btn-outline", "btn-sm");
        edit.setOnAction(e -> showEditListingDialog(l));

        /* 3.7.5 / 3.7.7 A takedown applies only while the listing is still in circulation (BR-20);
         * the tooltip says which state blocks it, so a greyed button is not a dead end. */
        Button takeDown = new Button("Remove");
        takeDown.getStyleClass().addAll("btn-danger", "btn-sm");
        takeDown.setDisable(!ListingService.canBeTakenDown(l.getStatus()));
        if (takeDown.isDisabled()) {
            takeDown.setTooltip(new Tooltip("A " + l.getStatusDisplay() + " listing cannot be taken down."));
        }
        takeDown.setOnAction(e -> takeDownListing(l));

        /* 3.7.5 / 3.7.9 The permanent deletion stays enabled on every row: A12 asks the refusal to
         * list what stands in the way, and a greyed button could never show that. */
        Button delete = new Button("Delete");
        delete.getStyleClass().addAll("btn-danger", "btn-sm");
        delete.setOnAction(e -> removeListing(l));

        row.getChildren().addAll(info, details, edit, takeDown, delete);
        return row;
    }

    /* 3.7.10 A13: a title that does not match keeps the dialog open, clears the field and says what
     * is wrong, so the confirmation is retried in place instead of being started over.
     *
     * 3.7 BR-24: a listing that carries trading history cannot be deleted; the takedown of BR-23 is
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
        showDeleteListingDialog(listing);
    }

    private void showDeleteListingDialog(Listing listing) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Delete Listing");
        dialog.setHeaderText("Permanently delete '" + listing.getTitle() + "'?");
        dialog.initOwner(ownerWindow());

        Label warning = new Label("This cannot be undone.");
        warning.setStyle("-fx-text-fill: #c62828; -fx-font-weight: bold;");

        VBox removed = summaryBlock("Will be deleted", List.of(
                "the listing '" + listing.getTitle() + "'",
                "its photos"));
        VBox kept = summaryBlock("Will be kept", List.of(
                "its offers",
                "its deals",
                "its reports"));

        Label instruction = new Label("Type " + listing.getTitle() + " to confirm.");
        instruction.setStyle(META_STYLE);
        TextField confirmField = new TextField();
        confirmField.setPromptText(listing.getTitle());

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
            if (!typed.equals(listing.getTitle())) {
                error.setText("The listing title does not match. Type it exactly as shown.");
                confirmField.clear();
                event.consume();
                return;
            }
            ServiceResult result = listingService.deletePermanently(
                    listing.getId(), typed, currentAdminUsername());
            if (!result.isSuccess()) {
                error.setText(String.join("\n", result.getMessages()));
                event.consume();
                return;
            }
            deleted[0] = true;
        });

        dialog.showAndWait();
        if (deleted[0]) {
            new Alert(Alert.AlertType.INFORMATION,
                    "Listing '" + listing.getTitle() + "' deleted.").showAndWait();
            showAllListings();
        }
    }

    /* 3.7.7 BR-23: the reason is asked for and confirmed in one dialog (BR-19). The service settles
     * the offers, the running deals and the open reports of that listing in a single transaction. */
    private void takeDownListing(Listing listing) {
        Optional<String> reason = DialogService.promptReason(ownerWindow(), "Take Down Listing",
                "Why is '" + listing.getTitle() + "' being taken down? The seller and every buyer with"
                        + " an active offer are told.", MAX_REASON_LENGTH);
        if (reason.isEmpty()) {
            return;
        }
        ServiceResult result = listingService.takeDown(
                listing.getId(), reason.get(), currentAdminUsername());
        if (!result.isSuccess()) {
            new Alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages())).showAndWait();
        }
        showAllListings();
    }

    /* 3.7.4 UC-A1 step 4.2.4: the full record, every photo, the offers and deals behind it, and its
     * reports. Opening the details counts as a view, which is where the counter of the brief moves. */
    private void showListingDetails(Listing listing) {
        listingService.incrementViewCount(listing.getId());
        Listing current = listingService.find(listing.getId()).orElse(listing);

        GridPane fields = new GridPane();
        fields.setHgap(12);
        fields.setVgap(6);
        int row = 0;
        addField(fields, row++, "Title", current.getTitle());
        addField(fields, row++, "Seller", current.getSellerFullName() + " (@" + current.getSellerUsername() + ")");
        addField(fields, row++, "Category", current.getCategory());
        addField(fields, row++, "Type", current.getTypeDisplay());
        addField(fields, row++, "Condition", current.getCondition());
        addField(fields, row++, "Price", current.getPriceDisplay());
        addField(fields, row++, "Lending days",
                current.getLendingDays() == null ? "-" : current.getLendingDays() + " day(s)");
        addField(fields, row++, "Meet-up", current.getMeetupLocation());
        addField(fields, row++, "Posted", formatDateTime(current.getPostedAt()));
        addField(fields, row++, "Status", current.getStatusDisplay());
        addField(fields, row++, "Views", String.valueOf(current.getViewCount()));
        addField(fields, row++, "Reviewed by", current.getReviewedBy());
        addField(fields, row++, "Rejection reason", current.getRejectionReason());
        addField(fields, row++, "Takedown reason", current.getRemovedReason());
        addField(fields, row, "Written by admin", current.isCreatedByAdmin()
                ? "yes (" + current.getCreatedBy() + ")" : "no");

        List<String> offers = listingService.offersFor(current.getId()).stream()
                .map(offer -> "@" + offer.getBuyerUsername() + " · " + offer.getStatus().getLabel()
                        + (offer.getPrice() == null ? "" : " · HK$ " + offer.getPrice()))
                .toList();
        List<String> deals = dealService.forListing(current.getId()).stream()
                .map(deal -> deal.getListingTitle() + " · @" + deal.getBuyerUsername() + " → @"
                        + deal.getSellerUsername() + " · " + deal.getStatusDisplay())
                .toList();
        List<String> reports = reportService.forListing(current.getId()).stream()
                .map(report -> "@" + report.getBuyerUsername() + " · " + report.getStatusDisplay()
                        + " · " + report.getReason())
                .toList();

        VBox body = new VBox(10, fields,
                section("Description", List.of(current.getDescription() == null ? "-" : current.getDescription())),
                section("Photos", List.of()),
                photoStrip(current.getPhotoPaths()),
                section("Offers", offers),
                section("Deals", deals),
                section("Reports", reports));
        showDialog("Listing Details", current.getTitle(), body);
    }

    /* 3.7.6 BR-21: the same fields as the seller's form (2.3), the seller read-only, and the status
     * untouched -- an edit changes what the listing says, not where it is in its life. Re-checking a
     * changed type is left to ListingValidator inside saveEdits. */
    private void showEditListingDialog(Listing listing) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit Listing");
        dialog.setHeaderText("Edit '" + listing.getTitle() + "'");
        dialog.initOwner(ownerWindow());

        ComboBox<String> typeBox = new ComboBox<>(FXCollections.observableArrayList(
                ListingType.SELL.getLabel(), ListingType.LEND.getLabel(),
                ListingType.GIVEAWAY.getLabel()));
        typeBox.setValue(listing.getType() == null ? null : listing.getType().getLabel());
        typeBox.setMaxWidth(Double.MAX_VALUE);

        TextField nameField = new TextField(listing.getTitle());

        ComboBox<String> categoryBox = new ComboBox<>(
                FXCollections.observableArrayList(ReferenceData.CATEGORIES));
        categoryBox.setValue(listing.getCategory());
        categoryBox.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> conditionBox = new ComboBox<>(
                FXCollections.observableArrayList(ReferenceData.CONDITIONS));
        conditionBox.setValue(listing.getCondition());
        conditionBox.setMaxWidth(Double.MAX_VALUE);

        TextArea descriptionArea = new TextArea(
                listing.getDescription() == null ? "" : listing.getDescription());
        descriptionArea.setPrefRowCount(3);
        descriptionArea.setWrapText(true);

        TextField priceField = new TextField(plainNumber(listing.getPrice()));
        priceField.setPromptText("Price (HK$) - required for Sell");

        TextField daysField = new TextField(
                listing.getLendingDays() == null ? "" : String.valueOf(listing.getLendingDays()));
        daysField.setPromptText("Lending duration in days - required for Lend");

        ComboBox<String> meetupBox = new ComboBox<>(
                FXCollections.observableArrayList(ReferenceData.HKUST_LOCATIONS));
        meetupBox.setValue(listing.getMeetupLocation());
        meetupBox.setMaxWidth(Double.MAX_VALUE);

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(8);
        form.addRow(0, new Label("Seller"), new Label("@" + listing.getSellerUsername() + " (read-only)"));
        form.addRow(1, new Label("Type"), typeBox);
        form.addRow(2, new Label("Item name"), nameField);
        form.addRow(3, new Label("Category"), categoryBox);
        form.addRow(4, new Label("Condition"), conditionBox);
        form.addRow(5, new Label("Description"), descriptionArea);
        form.addRow(6, new Label("Price (Sell only)"), priceField);
        form.addRow(7, new Label("Lending days (Lend only)"), daysField);
        form.addRow(8, new Label("Meet-up location"), meetupBox);

        Label error = new Label();
        error.setStyle("-fx-text-fill: #c62828;");
        error.setWrapText(true);

        /* 3.7.6 The photos are edited in place: a slot is replaced or dropped, and the chosen files
         * are copied when Save is pressed so that closing the dialog leaves the stored ones alone. */
        PhotoEditor photos = new PhotoEditor(listing.getPhotoPaths());
        VBox body = new VBox(10, form, photos.node(), error);
        body.setPadding(new Insets(12, 0, 0, 0));
        dialog.getDialogPane().setContent(body);

        ButtonType saveButton = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelButton = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButton, cancelButton);

        boolean[] saved = {false};
        dialog.getDialogPane().lookupButton(saveButton).addEventFilter(ActionEvent.ACTION, event -> {
            Double price = parseDouble(priceField.getText());
            Integer days = parseInteger(daysField.getText());
            if (!priceField.getText().isBlank() && price == null) {
                error.setText("Enter a number for the price.");
                event.consume();
                return;
            }
            if (!daysField.getText().isBlank() && days == null) {
                error.setText("Enter a whole number of days.");
                event.consume();
                return;
            }

            Listing draft = new Listing();
            draft.setId(listing.getId());
            draft.setSellerId(listing.getSellerId());
            draft.setSellerUsername(listing.getSellerUsername());
            draft.setSellerFullName(listing.getSellerFullName());
            draft.setPhotoPaths(plannedPhotos(photos.size()));
            draft.setTitle(nameField.getText());
            draft.setDescription(descriptionArea.getText());
            draft.setCategory(categoryBox.getValue());
            draft.setCondition(conditionBox.getValue());
            draft.setMeetupLocation(meetupBox.getValue());
            draft.setType(typeFromLabel(typeBox.getValue()));
            draft.setPrice(price);
            draft.setLendingDays(days);

            /* The fields are judged before a file is copied: a rejected edit must not leave the
             * stored photos replaced by ones the form would not have accepted. */
            List<String> failures = ListingValidator.validate(draft);
            if (!failures.isEmpty()) {
                error.setText(String.join("\n", failures));
                event.consume();
                return;
            }
            try {
                draft.setPhotoPaths(photos.apply(listing.getId()));
            } catch (PhotoStoreException failed) {
                error.setText(failed.getMessage());
                event.consume();
                return;
            }

            ServiceResult result = listingService.saveEdits(draft, currentAdminUsername());
            if (!result.isSuccess()) {
                error.setText(String.join("\n", result.getMessages()));
                event.consume();
                return;
            }
            saved[0] = true;
        });

        dialog.showAndWait();
        if (saved[0]) {
            new Alert(Alert.AlertType.INFORMATION, "Listing updated.").showAndWait();
            showAllListings();
        }
    }

    private ListingType typeFromLabel(String label) {
        return Arrays.stream(ListingType.values())
                .filter(type -> type.getLabel().equals(label))
                .findFirst().orElse(null);
    }

    private Double parseDouble(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Double.valueOf(text.trim());
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }

    private Integer parseInteger(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }

    private String plainNumber(Double value) {
        if (value == null) {
            return "";
        }
        return value == Math.floor(value) ? String.valueOf(value.intValue()) : String.valueOf(value);
    }

    /* 3.7.11 / 3.7.12 BR-22: the entry goes live under the chosen seller, records that an
     * administrator wrote it, and tells the seller. The picker lists every seller, deactivated ones
     * included, so that choosing one shows the refusal of A9 instead of a missing row. */
    private void showCreateListingOnBehalfDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Listing");
        dialog.setHeaderText("Create a listing on behalf of a seller");
        dialog.initOwner(ownerWindow());

        List<User> sellers = userService.usersByRole(UserRole.SELLER);
        ComboBox<User> sellerBox = new ComboBox<>();
        sellerBox.setMaxWidth(Double.MAX_VALUE);
        sellerBox.setPromptText("Choose a seller");
        sellerBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(User seller) {
                return seller == null ? "" : sellerLabel(seller);
            }

            @Override
            public User fromString(String text) {
                return null;
            }
        });

        TextField sellerSearch = new TextField();
        sellerSearch.setPromptText("Search seller by username or full name");
        sellerSearch.textProperty().addListener(
                (observable, oldText, newText) -> refreshSellerChoices(sellerBox, sellers, newText));
        refreshSellerChoices(sellerBox, sellers, "");

        ComboBox<String> typeBox = new ComboBox<>(FXCollections.observableArrayList(
                ListingType.SELL.getLabel(), ListingType.LEND.getLabel(),
                ListingType.GIVEAWAY.getLabel()));
        typeBox.setValue(ListingType.SELL.getLabel());
        typeBox.setMaxWidth(Double.MAX_VALUE);

        TextField nameField = new TextField();

        ComboBox<String> categoryBox = new ComboBox<>(
                FXCollections.observableArrayList(ReferenceData.CATEGORIES));
        categoryBox.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> conditionBox = new ComboBox<>(
                FXCollections.observableArrayList(ReferenceData.CONDITIONS));
        conditionBox.setMaxWidth(Double.MAX_VALUE);

        TextArea descriptionArea = new TextArea();
        descriptionArea.setPrefRowCount(3);
        descriptionArea.setWrapText(true);

        TextField priceField = new TextField();
        priceField.setPromptText("Price (HK$) - required for Sell");

        TextField daysField = new TextField();
        daysField.setPromptText("Lending duration in days - required for Lend");

        ComboBox<String> meetupBox = new ComboBox<>(
                FXCollections.observableArrayList(ReferenceData.HKUST_LOCATIONS));
        meetupBox.setMaxWidth(Double.MAX_VALUE);

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(8);
        VBox sellerPicker = new VBox(4, sellerSearch, sellerBox);
        GridPane.setHgrow(sellerPicker, Priority.ALWAYS);
        form.addRow(0, new Label("Seller"), sellerPicker);
        form.addRow(1, new Label("Type"), typeBox);
        form.addRow(2, new Label("Item name"), nameField);
        form.addRow(3, new Label("Category"), categoryBox);
        form.addRow(4, new Label("Condition"), conditionBox);
        form.addRow(5, new Label("Description"), descriptionArea);
        form.addRow(6, new Label("Price (Sell only)"), priceField);
        form.addRow(7, new Label("Lending days (Lend only)"), daysField);
        form.addRow(8, new Label("Meet-up location"), meetupBox);

        Label error = new Label();
        error.setStyle("-fx-text-fill: #c62828;");
        error.setWrapText(true);

        /* 3.7.11 The picker is the one the edit dialog uses, so both forms store photos the same way. */
        PhotoEditor photos = new PhotoEditor(List.of());

        VBox body = new VBox(10, form, photos.node(), error);
        body.setPadding(new Insets(12, 0, 0, 0));
        dialog.getDialogPane().setContent(body);
        dialog.getDialogPane().setPrefWidth(520);

        ButtonType createButton = new ButtonType("Create", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelButton = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(createButton, cancelButton);

        boolean[] created = {false};
        String[] notice = {null};
        dialog.getDialogPane().lookupButton(createButton).addEventFilter(ActionEvent.ACTION, event -> {
            User seller = sellerBox.getSelectionModel().getSelectedItem();
            if (seller == null) {
                error.setText("Choose the seller this listing belongs to.");
                event.consume();
                return;
            }
            Double price = parseDouble(priceField.getText());
            Integer days = parseInteger(daysField.getText());
            if (!priceField.getText().isBlank() && price == null) {
                error.setText("Enter a number for the price.");
                event.consume();
                return;
            }
            if (!daysField.getText().isBlank() && days == null) {
                error.setText("Enter a whole number of days.");
                event.consume();
                return;
            }

            Listing draft = new Listing();
            draft.setTitle(nameField.getText());
            draft.setDescription(descriptionArea.getText());
            draft.setCategory(categoryBox.getValue());
            draft.setCondition(conditionBox.getValue());
            draft.setMeetupLocation(meetupBox.getValue());
            draft.setType(typeFromLabel(typeBox.getValue()));
            draft.setPrice(price);
            draft.setLendingDays(days);

            ServiceResult result = listingService.createOnBehalf(
                    seller.getUsername(), draft, currentAdminUsername());
            if (!result.isSuccess()) {
                error.setText(String.join("\n", result.getMessages()));
                event.consume();
                return;
            }
            /* The entry exists now, so its identifier can name the photo directory. A photo that
             * cannot be stored is reported once the dialog closes: the listing is already published
             * and a retry would create a duplicate, so only the photos are given up. */
            if (photos.size() > 0) {
                try {
                    draft.setPhotoPaths(photos.apply(draft.getId()));
                    ServiceResult attached = listingService.saveEdits(draft, currentAdminUsername());
                    if (!attached.isSuccess()) {
                        notice[0] = String.join("\n", attached.getMessages());
                    }
                } catch (PhotoStoreException failed) {
                    notice[0] = failed.getMessage();
                }
            }
            created[0] = true;
        });

        dialog.showAndWait();
        if (created[0]) {
            String message = notice[0] == null
                    ? "Listing created and published on the seller's behalf."
                    : "Listing created, but its photos could not be saved: " + notice[0];
            new Alert(Alert.AlertType.INFORMATION, message).showAndWait();
            showAllListings();
        }
    }

    /* 3.7.11 A seller is shown by username and full name, with the deactivated ones marked so the
     * administrator can see why the service would refuse them (A9). */
    private static String sellerLabel(User seller) {
        return "@" + seller.getUsername() + " · " + seller.getFullName()
                + (seller.isActive() ? "" : " · deactivated");
    }

    /* 3.7.11 The search box narrows the picker by username or full name, ignoring case. A choice
     * the new text no longer matches is dropped from the list and the selection with it, so Create
     * asks for a seller again instead of keeping an account the administrator cannot see. */
    private void refreshSellerChoices(ComboBox<User> picker, List<User> sellers, String keyword) {
        User chosen = picker.getSelectionModel().getSelectedItem();
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        List<User> matching = new ArrayList<>();
        for (User seller : sellers) {
            if (needle.isEmpty()
                    || seller.getUsername().toLowerCase().contains(needle)
                    || (seller.getFullName() != null
                    && seller.getFullName().toLowerCase().contains(needle))) {
                matching.add(seller);
            }
        }
        picker.setItems(FXCollections.observableArrayList(matching));
        picker.setPromptText(matching.isEmpty() ? "No seller matches the search" : "Choose a seller");
        if (chosen != null && matching.contains(chosen)) {
            picker.getSelectionModel().select(chosen);
        }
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

    /* 3.5 The All Deals Record (UC-A3 3.1). A read-only page: the filter bar narrows a table of seven
     * columns, an open row shows the whole record, and the same rows can be exported as they stand.
     *
     * Every row is asked for through dealService rather than a repository (4.1), so the screen holds no
     * SQL; nothing on the page writes, because finishing, returning and cancelling a trade belong to the
     * buyer and seller flows (3.5.6). */
    @FXML
    private void showDeals() {
        setActive(btnDeals, "All Deals Record");
        contentPane.getChildren().clear();

        VBox root = new VBox(12);
        root.setPadding(new Insets(4));

        /* 3.5.4 One label carries the empty wording, toggled rather than added and removed, so the table
         * stays where it is and a change of filter keeps the scroll position and the selected row. */
        Label emptyLabel = new Label();
        emptyLabel.getStyleClass().add("subtitle-label");
        emptyLabel.setWrapText(true);
        emptyLabel.setManaged(false);
        emptyLabel.setVisible(false);

        TableView<Deal> table = buildDealTable();
        VBox listBox = new VBox(8, emptyLabel, table);
        VBox.setVgrow(table, Priority.ALWAYS);

        /* 3.5.7 The count on the left, the export on the right, and a spacer that takes the slack so the
         * count does not drift to the middle when the window grows. Both are refreshed with the rows. */
        Label countLabel = new Label();
        countLabel.getStyleClass().add("subtitle-label");

        Button exportButton = new Button("Export CSV");
        exportButton.getStyleClass().add("btn-outline");
        exportButton.setOnAction(e -> exportDeals(List.copyOf(dealRows)));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox toolRow = new HBox(10, countLabel, spacer, exportButton);
        toolRow.setAlignment(Pos.CENTER_LEFT);

        FlowPane bar = buildDealFilterBar(
                () -> refreshDealList(emptyLabel, countLabel, exportButton));

        VBox.setVgrow(listBox, Priority.ALWAYS);
        root.getChildren().addAll(bar, toolRow, listBox);
        contentPane.getChildren().add(root);

        refreshDealList(emptyLabel, countLabel, exportButton);
    }

    /* 3.5.1 / 3.5.2 The table is built once and fed through the dealRows field, so a change of filter
     * only replaces the contents: the scroll position and the selected row survive. The seven columns
     * are the fields of UC-A3 3.1.1; the two non-text ones are turned into wording here rather than
     * by a cell formatter, so what the export of 3.5.7 writes is what the screen shows.
     *
     * A deal with neither borrowEnd nor completedAt prints "-" in the second date column, which is the
     * "where there is one" of the requirement. The placeholder is left empty because 3.5.4 owns the
     * wording of an empty table. */
    private TableView<Deal> buildDealTable() {
        TableView<Deal> table = new TableView<>(dealRows);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label(""));

        TableColumn<Deal, String> titleCol = new TableColumn<>("Item Title");
        titleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getListingTitle()));
        titleCol.setPrefWidth(180);

        TableColumn<Deal, String> buyerCol = new TableColumn<>("Buyer");
        buyerCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getBuyerUsername()));
        buyerCol.setPrefWidth(100);

        TableColumn<Deal, String> sellerCol = new TableColumn<>("Seller");
        sellerCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSellerUsername()));
        sellerCol.setPrefWidth(100);

        TableColumn<Deal, String> typeCol = new TableColumn<>("Deal Type");
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(
                DealCsv.typeText(c.getValue().getDealType())));
        typeCol.setPrefWidth(100);

        TableColumn<Deal, String> startCol = new TableColumn<>("Start Date");
        startCol.setCellValueFactory(c -> new SimpleStringProperty(dateText(
                c.getValue().getBorrowStart())));
        startCol.setPrefWidth(100);

        /* The trade ends either by the item coming back or by the sale completing, and the seeded
         * rows can carry neither, which is why both are tried before printing the dash. */
        TableColumn<Deal, String> closeCol = new TableColumn<>("Return / Complete");
        closeCol.setCellValueFactory(c -> new SimpleStringProperty(closeDateText(c.getValue())));
        closeCol.setPrefWidth(130);

        TableColumn<Deal, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatusDisplay()));
        statusCol.setPrefWidth(110);

        table.getColumns().addAll(titleCol, buyerCol, sellerCol, typeCol, startCol, closeCol, statusCol);

        table.setRowFactory(tv -> {
            TableRow<Deal> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                showDealDetails(row.getItem());
            });
            return row;
        });

        return table;
    }

    /* 3.5.5 The full record of one deal (UC-A3 3.1.4): the listing with its fields, both parties, every
     * status the trade passed with its time, the review when there is one, and the reports on that
     * listing. Reading changes nothing (UC-A3 3.1.5), so the view count of the listing is left alone --
     * showListingDetails raises it, this does not. There is no action in this dialog either: a review is
     * hidden in the ALL RATINGS activity, never from a deal (3.5.6). */
    private void showDealDetails(Deal deal) {
        if (deal == null) {
            return;
        }

        GridPane transaction = new GridPane();
        transaction.setHgap(12);
        transaction.setVgap(6);
        int row = 0;
        addField(transaction, row++, "Deal id", deal.getId());
        addField(transaction, row++, "Item title", deal.getListingTitle());
        addField(transaction, row++, "Deal type", DealCsv.typeText(deal.getDealType()));
        addField(transaction, row++, "Status", deal.getStatusDisplay());
        addField(transaction, row++, "Offer price",
                deal.getOfferPrice() == null ? null : "HK$ " + deal.getOfferPrice());
        addField(transaction, row++, "Start date", dateText(deal.getBorrowStart()));
        addField(transaction, row++, "Return date", dateText(deal.getBorrowEnd()));
        addField(transaction, row++, "Opened at", formatDateTime(deal.getCreatedAt()));
        addField(transaction, row++, "Completed at", formatDateTime(deal.getCompletedAt()));
        addField(transaction, row, "Rated", deal.isRated() ? "Yes" : "No");

        Listing listing = listingService.find(deal.getListingId()).orElse(null);
        List<String> listingLines = listing == null
                ? List.of("The listing is no longer stored.")
                : List.of(
                        "Title: " + orDash(listing.getTitle()),
                        "Category: " + orDash(listing.getCategory()),
                        "Type: " + orDash(listing.getTypeDisplay()),
                        "Condition: " + orDash(listing.getCondition()),
                        "Price: " + orDash(listing.getPriceDisplay()),
                        "Lending days: " + (listing.getLendingDays() == null
                                ? "-" : listing.getLendingDays() + " day(s)"),
                        "Meet-up: " + orDash(listing.getMeetupLocation()),
                        "Posted: " + formatDateTime(listing.getPostedAt()),
                        "Listing status: " + orDash(listing.getStatusDisplay()),
                        "Views: " + listing.getViewCount());

        /* The trade passes through these one after another; the times come from the table of 9.12, so an
         * empty list means the history of that deal was never written rather than that nothing happened. */
        List<String> history = dealService.historyFor(deal.getId()).stream()
                .map(change -> change.getStatusDisplay() + " · " + formatDateTime(change.getChangedAt())
                        + " · " + (change.getActorUsername() == null || change.getActorUsername().isBlank()
                                ? "system" : "by " + change.getActorUsername()))
                .toList();

        /* 3.5.5 Hidden reviews are printed too, with the decision and its reason (BR-28), because the
         * administrator reading a deal is the one who has to see what was hidden about it. */
        List<String> reviews = reviewService.forDeal(deal.getId()).stream()
                .map(review -> review.getRating() + "/5 · @" + review.getBuyerUsername()
                        + " · " + formatDateTime(review.getCreatedAt())
                        + (review.getComment() == null || review.getComment().isBlank()
                                ? "" : " · " + review.getComment().trim())
                        + (review.isHidden()
                                ? " · hidden by " + orDash(review.getHiddenBy())
                                        + " (" + orDash(review.getHiddenReason()) + ")"
                                : ""))
                .toList();

        List<String> reports = reportService.forListing(deal.getListingId()).stream()
                .map(report -> "@" + report.getBuyerUsername() + " · " + report.getStatusDisplay()
                        + " · " + report.getReason())
                .toList();

        VBox body = new VBox(10, transaction,
                section("Buyer", List.of(partyLine(deal.getBuyerUsername()))),
                section("Seller", List.of(partyLine(deal.getSellerUsername()))),
                section("Listing", listingLines),
                photoStrip(listing == null ? List.of() : listing.getPhotoPaths()),
                section("Status history",
                        history.isEmpty() ? List.of("No transition was recorded for this deal.") : history),
                section("Review",
                        reviews.isEmpty() ? List.of("No review for this deal.") : reviews),
                section("Reports",
                        reports.isEmpty() ? List.of("No report on this listing.") : reports));
        showDialog("Deal Details", deal.getListingTitle(), body);
    }

    /* 3.5.5 A party of a deal, named by the username the trade was struck under (BR-27 keeps that text
     * after the account is gone). The account may no longer exist, so the missing case is spelled out
     * rather than reached through get(). */
    private String partyLine(String username) {
        if (username == null || username.isBlank()) {
            return "-";
        }
        return userService.find(username)
                .map(user -> orDash(user.getFullName()) + " (@" + user.getUsername() + ") · "
                        + (user.isActive() ? "active" : "deactivated"))
                .orElse("@" + username + " · account deleted");
    }

    private static String orDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    /* 3.5.7 What the tool row counts is the rows on the screen, not the rows in the database, so the
     * number always explains the table below it. The four states are listed in the order of the filter
     * bar; a record whose status is not one of them still counts in the total but in no breakdown. */
    private static String dealCounts(List<Deal> visible) {
        if (visible == null || visible.isEmpty()) {
            return "Total 0";
        }
        StringBuilder line = new StringBuilder("Total " + visible.size());
        for (DealStatus status : List.of(DealStatus.IN_PROGRESS, DealStatus.COMPLETED,
                DealStatus.RETURNED, DealStatus.CANCELLED)) {
            long count = visible.stream().filter(deal -> deal.getStatus() == status).count();
            line.append(" · ").append(status.getLabel()).append(' ').append(count);
        }
        return line.toString();
    }
     /* 3.5.7 The rows as they stand, written where the administrator chooses. A cancel is not a failure
      * and says nothing; a write that fails is reported with the file name, because otherwise the user
      * would believe the file was stored. The writing itself is DealCsv, which holds no window type. */
     private void exportDeals(List<Deal> visible) {
         if (visible == null || visible.isEmpty()) {
             return;
         }
         FileChooser chooser = new FileChooser();
         chooser.setTitle("Export deals");
         chooser.getExtensionFilters().add(
                 new FileChooser.ExtensionFilter("CSV files", "*.csv"));
         chooser.setInitialFileName("deals-" + LocalDate.now() + ".csv");
         File file = chooser.showSaveDialog(ownerWindow());
         if (file == null) {
             return;
         }
         try {
             DealCsv.write(file.toPath(), visible);
         } catch (IOException e) {
             Alert alert = new Alert(Alert.AlertType.ERROR);
             alert.setTitle("Export failed");
             alert.setHeaderText("Could not write " + file.getName());
             alert.setContentText(e.getMessage() == null
                     ? e.getClass().getSimpleName() : e.getMessage());
             alert.initOwner(ownerWindow());
             alert.showAndWait();
         }
     }

    /* 3.5.2 The closing date of a trade: the return date when there is one, otherwise the day it
     * completed; a dash when neither is stored. */
    private static String closeDateText(Deal deal) {
        if (deal.getBorrowEnd() != null) {
            return deal.getBorrowEnd().toString();
        }
        if (deal.getCompletedAt() != null) {
            return deal.getCompletedAt().toLocalDate().toString();
        }
        return "-";
    }

    /* 3.5.2 Dates print as the bare calendar day; the screen has no use for the time of day. */
    private static String dateText(LocalDate date) {
        return date == null ? "-" : date.toString();
    }

    /* 3.5.3 The filter bar is built once and never rebuilt, which is what keeps the caret in the keyword
     * box while the user types. Every control follows a Label, or a row of bare fields would not say which
     * one is the buyer; a cleared date writes null back, and null means that end of the range is open.
     * The type options are the wording of DealCsv, the same one the column and the export use. */
    private FlowPane buildDealFilterBar(Runnable onFilterChanged) {
        FlowPane bar = new FlowPane(10, 8);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(0, 4, 8, 4));

        ComboBox<String> typeBox = new ComboBox<>(FXCollections.observableArrayList(
                ALL_DEAL_TYPES, DealCsv.typeText(ListingType.SELL),
                DealCsv.typeText(ListingType.LEND), DealCsv.typeText(ListingType.GIVEAWAY)));
        typeBox.setValue(dealTypeFilter);
        typeBox.setPrefWidth(130);
        typeBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            dealTypeFilter = newValue == null ? ALL_DEAL_TYPES : newValue;
            onFilterChanged.run();
        });

        /* The states follow the reading order of the flow rather than the order of the enum, so the entry
         * the administrator reaches for most often is the first one below "any". */
        ComboBox<String> statusBox = new ComboBox<>(FXCollections.observableArrayList(
                ALL_DEAL_STATUSES, DealStatus.IN_PROGRESS.getLabel(), DealStatus.COMPLETED.getLabel(),
                DealStatus.RETURNED.getLabel(), DealStatus.CANCELLED.getLabel()));
        statusBox.setValue(dealStatusFilter);
        statusBox.setPrefWidth(130);
        statusBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            dealStatusFilter = newValue == null ? ALL_DEAL_STATUSES : newValue;
            onFilterChanged.run();
        });

        /* The pickers and the fields move together: each is filled from its field, and clearing a picker
         * writes null back. Otherwise the box would look empty while the query still carried a range the
         * user cannot see. Both ends cover the whole calendar day (9.3.10). */
        DatePicker fromPicker = new DatePicker(dealFrom);
        fromPicker.setPrefWidth(140);
        fromPicker.valueProperty().addListener((obs, oldValue, newValue) -> {
            dealFrom = newValue;
            onFilterChanged.run();
        });

        DatePicker toPicker = new DatePicker(dealTo);
        toPicker.setPrefWidth(140);
        toPicker.valueProperty().addListener((obs, oldValue, newValue) -> {
            dealTo = newValue;
            onFilterChanged.run();
        });

        /* The hint goes into the prompt, not into the constructor, which would put the sentence in as
         * the text the user has to delete before typing. */
        TextField buyerField = new TextField(dealBuyerFilter);
        buyerField.setPromptText("Buyer username");
        buyerField.setPrefWidth(140);
        buyerField.textProperty().addListener((obs, oldValue, newValue) -> {
            dealBuyerFilter = newValue == null ? "" : newValue;
            onFilterChanged.run();
        });

        TextField sellerField = new TextField(dealSellerFilter);
        sellerField.setPromptText("Seller username");
        sellerField.setPrefWidth(140);
        sellerField.textProperty().addListener((obs, oldValue, newValue) -> {
            dealSellerFilter = newValue == null ? "" : newValue;
            onFilterChanged.run();
        });

        TextField keywordField = new TextField(dealKeyword);
        keywordField.setPromptText("Title, buyer or seller");
        keywordField.setPrefWidth(180);
        keywordField.textProperty().addListener((obs, oldValue, newValue) -> {
            dealKeyword = newValue == null ? "" : newValue;
            onFilterChanged.run();
        });

        bar.getChildren().addAll(new Label("Type:"), typeBox, new Label("Status:"), statusBox,
                new Label("From:"), fromPicker, new Label("To:"), toPicker,
                new Label("Buyer:"), buyerField, new Label("Seller:"), sellerField,
                new Label("Search:"), keywordField);
        return bar;
    }

    /* 3.5.1 / 3.5.4 / 3.5.7 The single place that redraws the page for a new set of rows. Only the
     * contents of the table change, so the caret in the keyword box does not jump and the scroll position
     * survives a change of filter. The count, the empty wording and the state of the export all come from
     * the same list: computed apart, they would eventually disagree -- an empty table, a count of three,
     * and a button still offering to export. */
    private void refreshDealList(Label emptyLabel, Label countLabel, Button exportButton) {
        List<Deal> visible = visibleDeals();
        dealRows.setAll(visible);

        boolean empty = visible.isEmpty();
        emptyLabel.setText(empty ? emptyDealMessage() : "");
        emptyLabel.setVisible(empty);
        emptyLabel.setManaged(empty);

        countLabel.setText(dealCounts(visible));
        exportButton.setDisable(empty);
    }

    /* 3.5.4 The two empty states are told apart by whether any filter is set (UC-A3 A1 / A2). A1 says
     * the system holds no deals; A2 repeats the conditions, because an empty table the administrator
     * cannot explain is indistinguishable from a broken query. The wording comes from the fields
     * alone, so no second query is made to find out why the first one returned nothing. */
    private String emptyDealMessage() {
        boolean filtered = !ALL_DEAL_TYPES.equals(dealTypeFilter)
                || !ALL_DEAL_STATUSES.equals(dealStatusFilter)
                || dealFrom != null
                || dealTo != null
                || !trimmed(dealBuyerFilter).isEmpty()
                || !trimmed(dealSellerFilter).isEmpty()
                || !trimmed(dealKeyword).isEmpty();
        if (!filtered) {
            return "No deals in the system yet.";
        }
        String type = ALL_DEAL_TYPES.equals(dealTypeFilter) ? "any" : dealTypeFilter;
        String status = ALL_DEAL_STATUSES.equals(dealStatusFilter) ? "any" : dealStatusFilter;
        return "No deal matches these filters — type: " + type
                + ", status: " + status
                + ", buyer: " + orAny(dealBuyerFilter)
                + ", seller: " + orAny(dealSellerFilter)
                + ", from: " + (dealFrom == null ? "any" : dealFrom)
                + ", to: " + (dealTo == null ? "any" : dealTo)
                + ", search: " + orAny(dealKeyword) + ".";
    }

    private static String trimmed(String value) {
        return value == null ? "" : value.trim();
    }

    private static String orAny(String value) {
        String text = trimmed(value);
        return text.isEmpty() ? "any" : text;
    }

    /* 3.5.6 Nothing on this page writes: finishing, returning and cancelling a trade belong to the buyer
     * and seller flows, so the administrator only reads. The write paths are in 3.7 and 3.8. */

    /* 3.5.3 The one query path of the page. The buyer and seller boxes are usernames, while the repository
     * filters on account ids, so each is looked up first, and a name that matches no account yields no
     * rows rather than no condition -- otherwise a typo would list every trade instead of none. A blank
     * keyword is null, which means no condition; case and the three columns it covers belong to the
     * repository. */
    private List<Deal> visibleDeals() {
        String buyerName = dealBuyerFilter == null ? "" : dealBuyerFilter.trim();
        String buyerId = null;
        if (!buyerName.isEmpty()) {
            buyerId = userService.find(buyerName).map(User::getId).orElse("");
            if (buyerId.isEmpty()) {
                return List.of();
            }
        }

        String sellerName = dealSellerFilter == null ? "" : dealSellerFilter.trim();
        String sellerId = null;
        if (!sellerName.isEmpty()) {
            sellerId = userService.find(sellerName).map(User::getId).orElse("");
            if (sellerId.isEmpty()) {
                return List.of();
            }
        }

        String keyword = dealKeyword == null || dealKeyword.isBlank() ? null : dealKeyword;
        return dealService.filtered(selectedDealType(), selectedDealStatus(), buyerId, sellerId,
                dealFrom, dealTo, keyword);
    }

    /* 3.5.3 The wording of the dropdown turned back into the kind of trade it stands for. Anything else,
     * including the "any" entry, is null, which the repository reads as no condition. */
    private ListingType selectedDealType() {
        if (DealCsv.typeText(ListingType.SELL).equals(dealTypeFilter)) {
            return ListingType.SELL;
        }
        if (DealCsv.typeText(ListingType.LEND).equals(dealTypeFilter)) {
            return ListingType.LEND;
        }
        if (DealCsv.typeText(ListingType.GIVEAWAY).equals(dealTypeFilter)) {
            return ListingType.GIVEAWAY;
        }
        return null;
    }

    /* 3.5.3 The same reading for the status, whose wording is DealStatus.getLabel(). */
    private DealStatus selectedDealStatus() {
        for (DealStatus status : DealStatus.values()) {
            if (status.getLabel().equals(dealStatusFilter)) {
                return status;
            }
        }
        return null;
    }




    /* 3.8 UC-A3 ALL RATINGS: every review on the platform, hidden ones included (BR-28), with the
     * filters of step 3.2.2, the detail of step 3.2.4 and the two decisions of step 3.2.5.
     *
     * A change of filter redraws the rows only, the shape 3.5.3 uses, so typing in a username box
     * does not rebuild the box under the caret. A decision goes through showRatings, which rebuilds
     * the page from the stored filter fields. */

    @FXML
    private void showRatings() {
        setActive(btnRatings, "Seller Ratings Overview");
        contentPane.getChildren().clear();

        /* The sidebar stays clickable when the assembly failed, so every page guards its own
         * services; otherwise the first click after a failed start is a NullPointerException. */
        if (reviewService == null) {
            contentPane.getChildren().setAll(new Label(
                    "The database is not connected. Restart the application."));
            return;
        }

        VBox root = new VBox(10);
        root.setPadding(new Insets(4));

        Label emptyLabel = new Label();
        emptyLabel.getStyleClass().add("subtitle-label");
        emptyLabel.setWrapText(true);
        emptyLabel.setVisible(false);
        emptyLabel.setManaged(false);

        VBox listBox = new VBox(8);

        root.getChildren().addAll(buildRatingFilterBar(() -> refreshRatingList(listBox, emptyLabel)),
                emptyLabel, listBox);

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);

        refreshRatingList(listBox, emptyLabel);
    }

    /* 3.8.2 UC-A3 step 3.2.2: seller, buyer, score and a date range, combined with AND. ReviewService
     * takes ids, so a typed username is resolved first; a name that matches no account keeps no row
     * rather than falling through as "no filter". */
    private List<Review> filteredRatings() {
        String sellerId = null;
        String buyerId = null;
        if (hasText(ratingSellerFilter)) {
            Optional<User> seller = userService.find(usernameOnly(ratingSellerFilter));
            if (seller.isEmpty()) {
                return List.of();
            }
            sellerId = seller.get().getId();
        }
        if (hasText(ratingBuyerFilter)) {
            Optional<User> buyer = userService.find(usernameOnly(ratingBuyerFilter));
            if (buyer.isEmpty()) {
                return List.of();
            }
            buyerId = buyer.get().getId();
        }
        return reviewService.filtered(sellerId, buyerId, ratingScore(), ratingFromFilter, ratingToFilter);
    }

    private FlowPane buildRatingFilterBar(Runnable onFilterChanged) {
        FlowPane bar = new FlowPane(10, 8);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(0, 4, 8, 4));

        /* The hint goes into the prompt, not into the constructor, which would put the sentence in as
         * text the user has to delete before typing. */
        TextField sellerField = new TextField(ratingSellerFilter);
        sellerField.setPromptText("Seller username");
        sellerField.setPrefWidth(140);
        sellerField.textProperty().addListener((obs, oldValue, newValue) -> {
            ratingSellerFilter = newValue == null ? "" : newValue;
            onFilterChanged.run();
        });

        TextField buyerField = new TextField(ratingBuyerFilter);
        buyerField.setPromptText("Buyer username");
        buyerField.setPrefWidth(140);
        buyerField.textProperty().addListener((obs, oldValue, newValue) -> {
            ratingBuyerFilter = newValue == null ? "" : newValue;
            onFilterChanged.run();
        });

        ComboBox<String> scoreBox = new ComboBox<>(FXCollections.observableArrayList(
                ALL_RATING_SCORES, "5 stars", "4 stars", "3 stars", "2 stars", "1 star"));
        scoreBox.setValue(ratingScoreFilter);
        scoreBox.setPrefWidth(120);
        scoreBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            ratingScoreFilter = newValue == null ? ALL_RATING_SCORES : newValue;
            onFilterChanged.run();
        });

        /* Each end covers the whole calendar day (9.3.10), and clearing a picker writes null back so
         * the box never looks empty while the query still carries a range the user cannot see. */
        DatePicker fromPicker = new DatePicker(ratingFromFilter);
        fromPicker.setPromptText("From");
        fromPicker.setPrefWidth(140);
        fromPicker.valueProperty().addListener((obs, oldValue, newValue) -> {
            ratingFromFilter = newValue;
            onFilterChanged.run();
        });

        DatePicker toPicker = new DatePicker(ratingToFilter);
        toPicker.setPromptText("To");
        toPicker.setPrefWidth(140);
        toPicker.valueProperty().addListener((obs, oldValue, newValue) -> {
            ratingToFilter = newValue;
            onFilterChanged.run();
        });

        /* A picker cannot be emptied from the keyboard, so without this button one wrong date would
         * narrow the list until the application restarts. */
        Button clear = new Button("Clear filters");
        clear.getStyleClass().addAll("btn-outline", "btn-sm");
        clear.setOnAction(e -> {
            ratingSellerFilter = "";
            ratingBuyerFilter = "";
            ratingScoreFilter = ALL_RATING_SCORES;
            ratingFromFilter = null;
            ratingToFilter = null;
            showRatings();
        });

        bar.getChildren().addAll(sellerField, buyerField, scoreBox, fromPicker, toPicker, clear);
        return bar;
    }

    /* 3.8.1 / 3.8.7 UC-A3 step 3.2.1 with the two empty states of A1 and A2. A platform with no review
     * at all gets A1's wording even when a filter is set, because the filter is not why the list is
     * empty; only a list that has rows elsewhere gets A2, which echoes the criteria back. */
    private void refreshRatingList(VBox listBox, Label emptyLabel) {
        listBox.getChildren().clear();
        emptyLabel.setVisible(false);
        emptyLabel.setManaged(false);

        List<Review> reviews = filteredRatings();
        if (!reviews.isEmpty()) {
            for (Review review : reviews) {
                listBox.getChildren().add(ratingRow(review));
            }
            return;
        }

        int total = reviewService.allReviews().size();
        if (!hasRatingFilter() || total == 0) {
            emptyLabel.setText("No rating has been given yet.");
        } else {
            emptyLabel.setText("No rating matches these filters — " + ratingFilterDescription()
                    + ". Clear the filters to see all " + total + ".");
        }
        emptyLabel.setVisible(true);
        emptyLabel.setManaged(true);
    }

    /* 3.8.1 UC-A3 step 3.2.1: seller, buyer, item, score, comment, date and, for a hidden review, who
     * hid it, when and why. The decision is printed beside the flag rather than being carried by the
     * button label, because BR-28 requires it to be attributable. */
    private HBox ratingRow(Review review) {
        HBox row = new HBox(12);
        row.getStyleClass().add("card");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(12));

        VBox info = new VBox(4);
        HBox.setHgrow(info, Priority.ALWAYS);

        Label heading = new Label(starText(review.getRating()) + "  " + orDash(review.getListingTitle()));
        heading.setStyle("-fx-font-weight: bold;");

        Label comment = new Label(orDash(review.getComment()));
        comment.setWrapText(true);
        comment.setStyle("-fx-text-fill: #5a5a7a;");

        Label people = new Label("@" + orDash(review.getSellerUsername()) + " ← @"
                + orDash(review.getBuyerUsername()) + " · " + dateText(review.getCreatedAt() == null
                        ? null : review.getCreatedAt().toLocalDate()));
        people.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 11px;");

        info.getChildren().addAll(heading, comment, people);

        if (review.isHidden()) {
            Label hidden = new Label("Hidden by @" + orDash(review.getHiddenBy()) + " on "
                    + formatDateTime(review.getHiddenAt()) + " — " + orDash(review.getHiddenReason()));
            hidden.setWrapText(true);
            hidden.setStyle("-fx-text-fill: #c62828; -fx-font-size: 11px;");
            info.getChildren().add(hidden);
        }

        Button details = new Button("Details");
        details.getStyleClass().addAll("btn-outline", "btn-sm");
        details.setOnAction(e -> showRatingDetails(review));

        /* 3.8.6 BR-20: one action button, labelled for the state the row was built in. */
        Button action = new Button(review.isHidden() ? "Restore" : "Hide");
        action.getStyleClass().addAll("btn-outline", "btn-sm");
        action.setOnAction(e -> toggleReviewVisibility(review));

        row.getChildren().addAll(info, details, action);
        return row;
    }

    /* 3.8.3 UC-A3 step 3.2.4: the review in full, the deal it belongs to, the seller's average before
     * and after the action this review would take, and the earlier moderation of that seller's
     * reviews. Read only; the decision has its own button on the row. */
    private void showRatingDetails(Review review) {
        VBox body = new VBox(10);

        GridPane fields = new GridPane();
        fields.setHgap(12);
        fields.setVgap(6);
        int row = 0;
        addField(fields, row++, "Rating",
                starText(review.getRating()) + " (" + review.getRating() + "/5)");
        addField(fields, row++, "Item", review.getListingTitle());
        addField(fields, row++, "Seller", "@" + orDash(review.getSellerUsername()));
        addField(fields, row++, "Buyer", "@" + orDash(review.getBuyerUsername()));
        addField(fields, row++, "Date", formatDateTime(review.getCreatedAt()));
        addField(fields, row++, "Comment", review.getComment());
        addField(fields, row++, "Seller's reply", review.getSellerReply());
        addField(fields, row, "Hidden", review.isHidden()
                ? "Yes · by @" + orDash(review.getHiddenBy()) + " on "
                        + formatDateTime(review.getHiddenAt()) + " · " + orDash(review.getHiddenReason())
                : "No");
        body.getChildren().add(fields);

        /* A review may predate every deal, so the section says there is nothing to link to instead of
         * staying empty. */
        List<String> dealLines = new ArrayList<>();
        Optional<Deal> deal = dealService.find(review.getDealId());
        if (deal.isEmpty()) {
            dealLines.add("This rating is not linked to a deal that is still stored.");
        } else {
            Deal found = deal.get();
            dealLines.add(orDash(found.getListingTitle()) + " · "
                    + DealCsv.typeText(found.getDealType()) + " · " + orDash(found.getStatusDisplay()));
            dealLines.add("@" + orDash(found.getBuyerUsername()) + " from @"
                    + orDash(found.getSellerUsername()) + " · opened "
                    + formatDateTime(found.getCreatedAt()));
        }
        body.getChildren().add(section("Deal it belongs to", dealLines));

        body.getChildren().add(section("Seller's average", sellerAverageLines(review)));

        List<String> earlier = new ArrayList<>();
        Optional<User> seller = userService.find(review.getSellerUsername());
        if (seller.isPresent()) {
            for (Review other : reviewService.receivedBySeller(seller.get().getId())) {
                if (!other.isHidden()) {
                    continue;
                }
                earlier.add(starText(other.getRating()) + " · hidden by @" + orDash(other.getHiddenBy())
                        + " on " + formatDateTime(other.getHiddenAt())
                        + " · " + orDash(other.getHiddenReason())
                        + (other.getId().equals(review.getId()) ? " (this rating)" : ""));
            }
        }
        if (earlier.isEmpty()) {
            earlier.add("No rating of this seller has been hidden.");
        }
        body.getChildren().add(section("Earlier moderation of this seller's ratings", earlier));

        showDialog("Rating Details", orDash(review.getListingTitle()), body);
    }

    /* 3.8.3 UC-A3 step 3.2.4: the figure the seller's page shows now, and the figure it would show
     * after the decision this review would take. The "now" line reads the stored average, the same
     * number the user list prints, so the detail cannot contradict the screen the administrator
     * just came from; the stored figure counts visible reviews only (BR-28), which is why restoring
     * adds this rating and hiding takes it away (3.8.8: nothing left reads as "No rating yet"). */
    private List<String> sellerAverageLines(Review review) {
        Optional<User> seller = userService.find(review.getSellerUsername());
        if (seller.isEmpty()) {
            return List.of("The seller's account no longer exists.");
        }
        User account = seller.get();
        int count = account.getRatingCount();
        double average = account.getAverageRating();

        List<String> lines = new ArrayList<>();
        lines.add(averageLine("Now", count, average));
        if (review.isHidden()) {
            lines.add(averageLine("After restoring", count + 1,
                    (average * count + review.getRating()) / (count + 1)));
        } else if (count <= 1) {
            lines.add("After hiding: No rating yet");
        } else {
            lines.add(averageLine("After hiding", count - 1,
                    (average * count - review.getRating()) / (count - 1)));
        }
        return lines;
    }

    private String averageLine(String label, int count, double average) {
        return count == 0
                ? label + ": No rating yet"
                : label + ": " + plainNumber(average) + " from " + count + " rating(s)";
    }

    /* 3.8.4 / 3.8.5 BR-19, BR-20, BR-28: hiding needs a written reason and the reason dialog is also
     * the confirmation; restoring needs no reason but does ask for confirmation, because it puts the
     * review back on the seller's page. Either way ReviewService recalculates the seller's average,
     * so the figure on the user list changes with the flag here. */
    private void toggleReviewVisibility(Review review) {
        ServiceResult result;
        if (review.isHidden()) {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    "The rating appears on the seller's page again, and the buyer and the seller are told.",
                    ButtonType.OK, ButtonType.CANCEL);
            confirm.setHeaderText("Restore this rating?");
            confirm.initOwner(ownerWindow());
            Optional<ButtonType> answer = confirm.showAndWait();
            if (answer.isEmpty() || answer.get() != ButtonType.OK) {
                return;
            }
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
            reviewDecisionRefused(review, result);
            return;
        }
        showRatings();
    }

    /* 3.8.9 UC-A3 A3: a decision that lost the race names the state the review is in now and says that
     * nothing was stored, rather than repeating the service's refusal. The list is reloaded on every
     * branch, so a row never keeps showing a flag that is already out of date. */
    private void reviewDecisionRefused(Review review, ServiceResult result) {
        Optional<Review> current = reviewService.find(review.getId());
        Alert alert;
        if (current.isEmpty()) {
            alert = new Alert(Alert.AlertType.ERROR,
                    "Rating " + review.getId() + " is no longer stored. The list has been refreshed.");
            alert.setHeaderText("This rating cannot be found.");
        } else if (current.get().isHidden() != review.isHidden()) {
            Review latest = current.get();
            String state = latest.isHidden()
                    ? "hidden by @" + orDash(latest.getHiddenBy()) + " on "
                            + formatDateTime(latest.getHiddenAt())
                    : "visible";
            alert = new Alert(Alert.AlertType.WARNING,
                    "It is now " + state + ", and nothing has been stored.");
            alert.setHeaderText("This rating has already been "
                    + (latest.isHidden() ? "hidden" : "restored") + ".");
        } else {
            alert = new Alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages()));
        }
        alert.initOwner(ownerWindow());
        alert.showAndWait();
        showRatings();
    }

    /* 3.8.2 The score labels are "5 stars" .. "1 star", so the leading character carries the value. */
    private Integer ratingScore() {
        if (!hasText(ratingScoreFilter) || ALL_RATING_SCORES.equals(ratingScoreFilter)) {
            return null;
        }
        char first = ratingScoreFilter.charAt(0);
        return Character.isDigit(first) ? first - '0' : null;
    }

    private boolean hasRatingFilter() {
        return hasText(ratingSellerFilter) || hasText(ratingBuyerFilter)
                || ratingScore() != null || ratingFromFilter != null || ratingToFilter != null;
    }

    private String ratingFilterDescription() {
        List<String> parts = new ArrayList<>();
        if (hasText(ratingSellerFilter)) {
            parts.add("seller @" + usernameOnly(ratingSellerFilter));
        }
        if (hasText(ratingBuyerFilter)) {
            parts.add("buyer @" + usernameOnly(ratingBuyerFilter));
        }
        if (ratingScore() != null) {
            parts.add(ratingScoreFilter.toLowerCase());
        }
        if (ratingFromFilter != null) {
            parts.add("from " + dateText(ratingFromFilter));
        }
        if (ratingToFilter != null) {
            parts.add("to " + dateText(ratingToFilter));
        }
        return String.join(", ", parts);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /* A username may be typed with the @ the lists print, so it is stripped before the lookup. */
    private static String usernameOnly(String value) {
        String text = value == null ? "" : value.trim();
        return text.startsWith("@") ? text.substring(1).trim() : text;
    }

    private static String starText(int rating) {
        int stars = Math.max(0, Math.min(5, rating));
        return "★".repeat(stars) + "☆".repeat(5 - stars);
    }

    /* 3.6 UC-C2 View Notifications: the board of the signed-in administrator, with the filter of
     * step 4, the read markers of step 2, the two mark-read actions of step 6, the jump of step 5
     * (A3 when the record is gone) and the unread badge.
     *
     * Every action rebuilds the page through showNotifications rather than patching the list, which
     * is why the chosen category lives in notificationCategoryFilter: without the field, a rebuild
     * would reset the filter. toggleReviewVisibility and showReports redraw the same way.
     *
     * The badge changes the sidebar button's text instead of adding a node, so
     * AdminDashboardView.fxml is untouched, matching 3.9.8's refreshReportBadge. */

    @FXML
    private void showNotifications() {
        setActive(btnNotifications, "Admin Notifications");
        contentPane.getChildren().clear();

        /* The sidebar stays clickable when the assembly failed, so every page guards its own
         * services; otherwise the first click after a failed start is a NullPointerException. */
        if (notificationService == null) {
            contentPane.getChildren().setAll(new Label(
                    "The database is not connected. Restart the application."));
            return;
        }

        VBox root = new VBox(10);
        root.setPadding(new Insets(4));

        /* 3.6.7 Both empty states share this label; setManaged(false) keeps it from taking height
         * while it is hidden. */
        Label emptyLabel = new Label();
        emptyLabel.getStyleClass().add("subtitle-label");
        emptyLabel.setWrapText(true);
        emptyLabel.setVisible(false);
        emptyLabel.setManaged(false);

        VBox listBox = new VBox(8);

        root.getChildren().addAll(buildNotificationFilterBar(), emptyLabel, listBox);

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);

        refreshNotificationList(listBox, emptyLabel);

        /* 3.6.6 Same position as showReports: a reload recomputes the count, no second call
         * elsewhere. */
        refreshNotificationBadge();
    }

    /* 3.6.1 / 3.6.3 UC-C2 step 4 and step 6: the category picker and the "Mark all read" button.
     *
     * The four categories appear in the order step 3 lists them, not in EnumSet order, and every
     * option comes from getLabel() so a renamed category does not touch this screen.
     *
     * setValue must stay above setOnAction: ComboBox.setValue fires an action event, and a handler
     * already attached there would rebuild the page and come back to this line again.
     *
     * The button is greyed here rather than in refreshNotificationList because every rebuild builds
     * this bar afresh, so its state follows the count without extra bookkeeping. */
    private HBox buildNotificationFilterBar() {
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER_LEFT);

        ComboBox<String> categoryPicker = new ComboBox<>(FXCollections.observableArrayList(
                ALL_NOTIFICATION_CATEGORIES,
                NotificationCategory.SUBMISSION.getLabel(),
                NotificationCategory.MODERATION.getLabel(),
                NotificationCategory.ACCOUNT.getLabel(),
                NotificationCategory.SYSTEM.getLabel()
        ));
        categoryPicker.setValue(notificationCategoryFilter);
        categoryPicker.setOnAction(e -> {
            /* Clearing the selection would leave a blank box with no way back to "all". */
            String chosen = categoryPicker.getValue();
            notificationCategoryFilter = chosen == null ? ALL_NOTIFICATION_CATEGORIES : chosen;
            showNotifications();
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button markAllRead = new Button("Mark all read");
        markAllRead.getStyleClass().addAll("btn-outline", "btn-sm");
        markAllRead.setDisable(notificationService.countUnread(notificationBoardUsername()) == 0);
        markAllRead.setOnAction(e -> markVisibleNotificationsRead());

        bar.getChildren().addAll(categoryPicker, spacer, markAllRead);
        return bar;
    }

    /* 3.6.2 / 3.6.7 UC-C2 step 2 with the two empty states of A1 and A2. An account with nothing at
     * all gets A1's wording even when a filter is set, because the filter is not why the board is
     * empty; only a board that has rows elsewhere gets A2, which echoes the condition back. The
     * second empty state follows the shape of emptyDealMessage (3.5.4) and emptyListingMessage
     * (3.7.3). */
    private void refreshNotificationList(VBox listBox, Label emptyLabel) {
        listBox.getChildren().clear();
        emptyLabel.setVisible(false);
        emptyLabel.setManaged(false);

        String admin = notificationBoardUsername();
        NotificationCategory category = selectedNotificationCategory();
        List<Notification> visible = notificationService.forUser(admin, category);
        if (!visible.isEmpty()) {
            for (Notification notification : visible) {
                listBox.getChildren().add(notificationRow(notification));
            }
            return;
        }

        /* A1 first: a board with nothing at all is not a filtered board, so the wording must not
         * blame the filter. A2 only applies once the account does have notifications elsewhere. */
        int total = notificationService.forUser(admin).size();
        if (category == null || total == 0) {
            emptyLabel.setText("You have no notifications.");
        } else {
            emptyLabel.setText("No " + category.getLabel() + " notification. "
                    + "Clear the filter to see all " + total + ".");
        }
        emptyLabel.setVisible(true);
        emptyLabel.setManaged(true);
    }

    /* 3.6.2 / 3.6.3 / 3.6.4 One row of UC-C2 steps 2, 5 and 6: the read marker as a dot prefix
     * rather than a colour (colour alone is unreliable on the grey card), the fields of step 2, and
     * the two actions.
     *
     * Open stays enabled even without a target -- a few notifications carry none and A3 explains
     * that better than a dead button. Mark read is greyed once read; the two buttons are two
     * different actions, not two states of one, so 3.8.6's "show only one" does not apply here.
     *
     * A click on the row itself does nothing: two buttons already sit in it and a whole-row handler
     * would compete with them, while step 5 only asks for a way to open one. */
    private HBox notificationRow(Notification notification) {
        HBox row = new HBox(12);
        row.getStyleClass().add("card");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(12));

        VBox info = new VBox(4);
        HBox.setHgrow(info, Priority.ALWAYS);

        /* The dot is the read marker; colour alone is not reliable on the grey card background. */
        String title = notification.getTitle() == null ? "" : notification.getTitle();
        Label heading = new Label(notification.isRead() ? title : "● " + title);
        heading.setStyle("-fx-font-weight: bold;");

        Label message = new Label(notification.getMessage() == null ? "" : notification.getMessage());
        message.setWrapText(true);
        message.setStyle("-fx-text-fill: #5a5a7a;");

        Label meta = new Label(notification.getCategoryLabel() + " · " + notificationTimestamp(notification));
        meta.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 11px;");

        info.getChildren().addAll(heading, message, meta);

        /* Open stays enabled even without a target: a few notifications carry none, and
         * openNotificationTarget says so (A3) instead of leaving a dead button behind. */
        Button open = new Button("Open");
        open.getStyleClass().addAll("btn-outline", "btn-sm");
        open.setOnAction(e -> openNotificationTarget(notification));

        Button markRead = new Button("Mark read");
        markRead.getStyleClass().addAll("btn-outline", "btn-sm");
        markRead.setDisable(notification.isRead());
        markRead.setOnAction(e -> markNotificationRead(notification));

        row.getChildren().addAll(info, open, markRead);
        return row;
    }

    /* 3.6.2 The timestamp of UC-C2 step 2 in the format the board already used; a null one prints
     * a dash rather than throwing. */
    private String notificationTimestamp(Notification notification) {
        return notification.getTimestamp() == null
                ? "-"
                : notification.getTimestamp().format(DateTimeFormatter.ofPattern("dd MMM HH:mm"));
    }

    /* 3.6.4 / 3.6.5 UC-C2 step 5 and A3. Dispatch is on the stored target type, not on the category:
     * the type says which record to open while the category only says which board the notification
     * sits on, so a new notification that mixes the two keeps working here.
     *
     * Only three types reach an administrator. "listing" comes from a submission, "report" from a
     * moderation decision and "account" from an account change; "review" belongs to RATING, which
     * never reaches this board, and a few notifications (the one sent to the other administrators
     * when an account is deleted) carry no target at all.
     *
     * Every branch ends either in a mark-read or in an opened screen, never in silence. A jump marks
     * the notification read without rebuilding the board, so the target screen stays where it is
     * once the detail dialog closes; the branches that cannot open anything go through
     * markNotificationRead, which is what A3's "resume at {Mark Read}" means. An unknown type
     * degrades to "cannot open" rather than throwing. */
    private void openNotificationTarget(Notification notification) {
        String targetType = notification.getTargetType();
        String targetId = notification.getTargetId();

        if (targetType == null || targetId == null || targetId.isBlank()) {
            notificationNotOpenable("This notification does not point to a record.");
            markNotificationRead(notification);
            return;
        }
        if ("listing".equals(targetType)) {
            openSubmittedListing(targetId, notification);
        } else if ("report".equals(targetType)) {
            openReport(targetId, notification);
        } else if ("account".equals(targetType)) {
            openAccount(targetId, notification);
        } else {
            /* An unrecognised target type degrades to "cannot open", never to an exception. */
            notificationNotOpenable("This notification does not point to a record.");
            markNotificationRead(notification);
        }
    }

    /* ② of openNotificationTarget: a submission notification names a listing. The review queue
     * holds PENDING_REVIEW listings only, so one that has already been decided is reported as
     * gone rather than shown in a queue that no longer contains it. */
    private void openSubmittedListing(String listingId, Notification notification) {
        Optional<Listing> found = listingService.find(listingId);
        if (found.isEmpty()) {
            notificationNotOpenable("The record is no longer in the system.");
            markNotificationRead(notification);
            return;
        }
        Listing listing = found.get();
        if (listing.getStatus() != ListingStatus.PENDING_REVIEW) {
            notificationNotOpenable("This submission has already been reviewed.");
            markNotificationRead(notification);
            return;
        }
        showReview();
        showReviewDetails(listing);
        storeNotificationRead(notification);
        refreshNotificationBadge();
    }

    /* ③ of openNotificationTarget: a moderation notification names a report. One that has already
     * been decided still opens, because its history is what explains the decision (3.9.3). */
    private void openReport(String reportId, Notification notification) {
        Optional<ListingReport> found = reportService.find(reportId);
        if (found.isEmpty()) {
            notificationNotOpenable("The record is no longer in the system.");
            markNotificationRead(notification);
            return;
        }
        showReports();
        showReportDetails(found.get());
        storeNotificationRead(notification);
        refreshNotificationBadge();
    }

    /* ④ of openNotificationTarget: an account notification stores the user id, not the login name,
     * so UserService.findById is the lookup here -- find(String) would never match. */
    private void openAccount(String accountId, Notification notification) {
        Optional<User> found = userService.findById(accountId);
        if (found.isEmpty()) {
            notificationNotOpenable("The record is no longer in the system.");
            markNotificationRead(notification);
            return;
        }
        showUsers();
        showUserDetails(found.get());
        storeNotificationRead(notification);
        refreshNotificationBadge();
    }

    /* A3: the record is gone or was never named. No new screen opens; the caller then marks the
     * notification read, which is what "resume at {Mark Read}" means. */
    private void notificationNotOpenable(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.initOwner(ownerWindow());
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    /* Writes the read flag only. The two callers differ in what they redraw afterwards: a jump
     * leaves the target screen in place, the mark-read button rebuilds the board. */
    private void storeNotificationRead(Notification notification) {
        if (!notification.isRead()) {
            notificationService.markRead(notification.getId());
        }
    }

    /* 3.6.3 UC-C2 steps 6 and 7. The model is a snapshot read from the database, so the stored row
     * is what changes here, never the field. A4 needs nothing extra: this page has no selection
     * state to lose, because a read flag is only written by an action the administrator took. */
    private void markNotificationRead(Notification notification) {
        if (notification.isRead()) {
            return;
        }
        storeNotificationRead(notification);
        showNotifications();
    }

    /* 3.6.3 "Mark all read" covers every row the filter is showing, so it reuses the query the list
     * ran: "visible" and "marked" must be one set. NotificationService.markAllRead would also clear
     * the categories the filter hides, which is not what UC-C2 step 6 asks for. */
    private void markVisibleNotificationsRead() {
        String admin = notificationBoardUsername();
        for (Notification notification : notificationService.forUser(admin, selectedNotificationCategory())) {
            storeNotificationRead(notification);
        }
        showNotifications();
    }

    /* 3.6.6 The unread count on the sidebar entry, zero printing no number at all, which is the
     * shape refreshReportBadge already uses. The two leading spaces are part of the FXML text and
     * keep this button aligned with its neighbours.
     *
     * Called from initialize, so the count is right before the board is ever opened, and from
     * showNotifications, so it drops as soon as something is marked read. No other screen calls it:
     * this one is the only place where the count can change. */
    private void refreshNotificationBadge() {
        if (btnNotifications == null || notificationService == null) {
            return;
        }
        int unread = notificationService.countUnread(notificationBoardUsername());
        btnNotifications.setText(unread > 0
                ? "  Notifications (" + unread + ")"
                : "  Notifications");
    }

    /* The board belongs to the signed-in administrator; the literal "admin" covers a loader that
     * started without a session, which is the fallback the page already used. */
    private String notificationBoardUsername() {
        String admin = currentAdminUsername();
        return admin == null ? "admin" : admin;
    }

    /* null means "no filter". The field stores a label, so the mapping goes through getLabel()
     * rather than name(); an unrecognised value falls back to "no filter" instead of throwing. */
    private NotificationCategory selectedNotificationCategory() {
        if (ALL_NOTIFICATION_CATEGORIES.equals(notificationCategoryFilter)) {
            return null;
        }
        for (NotificationCategory category : NotificationCategory.adminCategories()) {
            if (category.getLabel().equals(notificationCategoryFilter)) {
                return category;
            }
        }
        return null;
    }

    /* 3.9.1 / 3.9.2 UC-A3 OPEN REPORTS: the queue lists the OPEN reports only, oldest first as the
     * repository returns them. Both decisions run through ReportService, which owns the state move
     * (OPEN to DISMISSED, or OPEN to ACTIONED together with the takedown). */
    @FXML
    private void showReports() {
        setActive(btnReports, "Reported Listings");
        contentPane.getChildren().clear();

        VBox root = new VBox(10);
        root.setPadding(new Insets(4));

        List<ListingReport> queue = reportService.openReports();
        if (queue.isEmpty()) {
            /* 3.9.2 A1: this page has no filter, so an empty queue is the only empty state there is. */
            Label empty = new Label("No open reports.");
            empty.getStyleClass().add("subtitle-label");
            root.getChildren().add(empty);
        } else {
            for (ListingReport report : queue) {
                root.getChildren().add(reportRow(report));
            }
        }

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        contentPane.getChildren().add(scroll);

        /* 3.9.8 The count changes with a decision, and the reloaded page keeps the label in step. */
        refreshReportBadge();
    }

    /* 3.9.2 One row per open report, carrying the fields of UC-A3 step 3.3.1 and the three actions.
     * The report is a snapshot taken when the page was built; a decision on a stale copy is refused
     * by the service and explained by reportDecisionRefused. */
    private HBox reportRow(ListingReport report) {
        HBox row = new HBox(12);
        row.getStyleClass().add("card");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(12));

        VBox info = new VBox(4);
        HBox.setHgrow(info, Priority.ALWAYS);

        Label title = new Label(report.getListingTitle() == null ? "-" : report.getListingTitle());
        title.setStyle("-fx-font-weight: bold;");

        Label meta = new Label("By @" + report.getBuyerUsername()
                + " · seller @" + report.getSellerUsername()
                + " · " + formatDateTime(report.getCreatedAt())
                + " · listing " + listingStatusText(report)
                + " · " + otherOpenReportsOnSameListing(report) + " other open report(s)");
        meta.setStyle(META_STYLE);
        meta.setWrapText(true);

        Label reason = new Label(report.getReason() == null ? "-" : report.getReason());
        reason.setWrapText(true);
        reason.setStyle(META_STYLE);

        info.getChildren().addAll(title, meta, reason);

        Button details = new Button("Details");
        details.getStyleClass().addAll("btn-outline", "btn-sm");
        details.setOnAction(e -> showReportDetails(report));

        Button dismiss = new Button("Dismiss");
        dismiss.getStyleClass().addAll("btn-outline", "btn-sm");
        dismiss.setOnAction(e -> dismissReport(report));

        /* 3.9.6 Greyed by canTakeDownReportedListing, with a tooltip saying why, so a disabled control
         * does not look like a broken one. */
        Button takeDown = new Button("Take Down");
        takeDown.getStyleClass().addAll("btn-outline", "btn-sm");
        boolean canTakeDown = canTakeDownReportedListing(report);
        takeDown.setDisable(!canTakeDown);
        if (!canTakeDown) {
            takeDown.setTooltip(new Tooltip(
                    "Only a live listing can be taken down; dismiss the report instead."));
        }
        takeDown.setOnAction(e -> takeDownReport(report));

        HBox actions = new HBox(8, details, dismiss, takeDown);
        actions.setAlignment(Pos.CENTER_RIGHT);

        row.getChildren().addAll(info, actions);
        return row;
    }

    /* 3.9.8 The open report count on the sidebar entry; zero prints no number at all, so the label
     * does not carry a permanent "(0)". Called from initialize and from showReports, which is enough
     * while this screen is the only place a report is decided. */
    private void refreshReportBadge() {
        if (btnReports == null || reportService == null) {
            return;
        }
        long open = reportService.countOpen();
        btnReports.setText(open > 0 ? "  Reports (" + open + ")" : "  Reports");
    }

    /* 3.9.2 The listing's current status. A report outlives the listing it names, so a deleted one
     * reads "deleted" rather than a dash, which would look like a field that failed to load. */
    private String listingStatusText(ListingReport report) {
        Optional<Listing> listing = listingService.find(report.getListingId());
        return listing.isEmpty() ? "deleted" : listing.get().getStatusDisplay();
    }

    /* 3.9.2 How many other open reports name the same listing: one complaint against an item, or
     * several, which is what makes a takedown the likelier decision. The report being printed is
     * excluded by id, because every read builds new objects. */
    private int otherOpenReportsOnSameListing(ListingReport report) {
        return (int) reportService.forListing(report.getListingId()).stream()
                .filter(other -> other.getStatus() == ListingReportStatus.OPEN)
                .filter(other -> !other.getId().equals(report.getId()))
                .count();
    }

    /* 3.9.3 UC-A3 step 3.3.2: the listing as a buyer sees it, the report in full, every earlier
     * report about the same listing with its outcome, and the seller's standing. Read only -- the two
     * decisions have entry points of their own. */
    private void showReportDetails(ListingReport report) {
        VBox body = new VBox(10);

        Optional<Listing> found = listingService.find(report.getListingId());
        if (found.isEmpty()) {
            body.getChildren().add(section("Listing", List.of(
                    "This listing has been deleted. The report kept its title, '"
                            + report.getListingTitle() + "', and its seller, @"
                            + report.getSellerUsername() + ".")));
        } else {
            Listing listing = found.get();
            GridPane fields = new GridPane();
            fields.setHgap(12);
            fields.setVgap(6);
            int row = 0;
            addField(fields, row++, "Title", listing.getTitle());
            addField(fields, row++, "Seller",
                    listing.getSellerFullName() + " (@" + listing.getSellerUsername() + ")");
            addField(fields, row++, "Category", listing.getCategory());
            addField(fields, row++, "Type", listing.getTypeDisplay());
            addField(fields, row++, "Condition", listing.getCondition());
            addField(fields, row++, "Price", listing.getPriceDisplay());
            addField(fields, row++, "Lending days",
                    listing.getLendingDays() == null ? "-" : listing.getLendingDays() + " day(s)");
            addField(fields, row++, "Meet-up", listing.getMeetupLocation());
            addField(fields, row++, "Status", listing.getStatusDisplay());
            addField(fields, row++, "Posted", formatDateTime(listing.getPostedAt()));
            addField(fields, row, "Description", listing.getDescription());
            body.getChildren().addAll(fields, photoStrip(listing.getPhotoPaths()));
        }

        body.getChildren().add(section("Report",
                List.of("@" + report.getBuyerUsername() + " · " + formatDateTime(report.getCreatedAt())
                                + " · " + report.getStatusDisplay(),
                        report.getReason() == null ? "-" : report.getReason())));

        /* The full history of the listing, not only the open ones: an administrator deciding the
         * current report has to see how the earlier complaints were settled. */
        List<String> history = new ArrayList<>();
        for (ListingReport other : reportService.forListing(report.getListingId())) {
            String line = "@" + other.getBuyerUsername() + " · " + other.getStatusDisplay()
                    + " · reported " + formatDateTime(other.getCreatedAt())
                    + (other.getId().equals(report.getId()) ? " (this report)" : "");
            if (other.getHandledBy() != null) {
                line += " · handled by @" + other.getHandledBy()
                        + " on " + formatDateTime(other.getHandledAt());
            }
            history.add(line);
        }
        body.getChildren().add(section("History of this listing", history));

        List<String> standing = new ArrayList<>();
        Optional<User> seller = userService.find(report.getSellerUsername());
        if (seller.isEmpty()) {
            standing.add("The seller's account no longer exists.");
        } else {
            User account = seller.get();
            standing.add(account.getRatingCount() == 0
                    ? "No rating yet"
                    : "Average " + plainNumber(account.getAverageRating()) + " from "
                            + account.getRatingCount() + " rating(s)");
            int hidden = reviewService.receivedBySeller(account.getId()).size() - account.getRatingCount();
            if (hidden > 0) {
                standing.add(hidden + " review(s) hidden from the seller's page");
            }
        }
        body.getChildren().add(section("Seller rating", standing));

        showDialog("Report Details", report.getListingTitle(), body);
    }

    /* 3.9.6 UC-A3 A6: only a live, reserved or lent listing can be taken down; on anything else the
     * button stays disabled and Dismiss is the only decision. ListingService.takeDown runs the same
     * test, which is what refuses a state that changed after this page was built. */
    private boolean canTakeDownReportedListing(ListingReport report) {
        Optional<Listing> listing = listingService.find(report.getListingId());
        return listing.isPresent() && ListingService.canBeTakenDown(listing.get().getStatus());
    }

    /* 3.9.4 UC-A3 step 3.3.3: dismissing takes no written reason and leaves the listing untouched
     * (BR-29); ReportService records who decided and tells the buyer. */
    private void dismissReport(ListingReport report) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "The listing stays as it is, and the buyer who filed the report is told the outcome.",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText("Dismiss the report about '" + report.getListingTitle() + "'?");
        confirm.initOwner(ownerWindow());
        Optional<ButtonType> answer = confirm.showAndWait();
        if (answer.isEmpty() || answer.get() != ButtonType.OK) {
            return;
        }

        ServiceResult result = reportService.dismiss(report.getId(), currentAdminUsername());
        if (!result.isSuccess()) {
            reportDecisionRefused(report, result);
            return;
        }
        showReports();
    }

    /* 3.9.5 UC-A3 step 3.3.4: the reason comes from the same dialog the takedown of 3.7.7 uses
     * (BR-19), and ListingService settles the listing together with every open report about it in a
     * single transaction, which is what BR-29 asks for. */
    private void takeDownReport(ListingReport report) {
        Optional<String> reason = DialogService.promptReason(ownerWindow(), "Take Down Reported Listing",
                "Reason for taking down '" + report.getListingTitle() + "'", MAX_REASON_LENGTH);
        if (reason.isEmpty()) {
            return;
        }

        ServiceResult result = reportService.takeDownReported(report.getId(), reason.get(),
                currentAdminUsername());
        if (!result.isSuccess()) {
            reportDecisionRefused(report, result);
            return;
        }
        new Alert(Alert.AlertType.INFORMATION,
                "The listing was taken down. Every open report about it is now actioned.").showAndWait();
        showReports();
    }

    /* 3.9.7 UC-A3 A5: a decision that lost the race names who decided and what the outcome was,
     * rather than repeating the service's refusal. The queue is reloaded on every branch, so the page
     * never keeps showing a report that is already closed. */
    private void reportDecisionRefused(ListingReport report, ServiceResult result) {
        Optional<ListingReport> current = reportService.find(report.getId());
        Alert alert;
        if (current.isEmpty()) {
            alert = new Alert(Alert.AlertType.ERROR, "Report " + report.getId()
                    + " is no longer on the queue. It has been refreshed.");
            alert.setHeaderText("This report cannot be found.");
        } else if (current.get().getStatus() != ListingReportStatus.OPEN) {
            ListingReport latest = current.get();
            alert = new Alert(Alert.AlertType.WARNING, "It was "
                    + latest.getStatusDisplay().toLowerCase() + " by "
                    + (latest.getHandledBy() == null ? "another administrator" : latest.getHandledBy())
                    + " on " + formatDateTime(latest.getHandledAt()) + ".");
            alert.setHeaderText("This report has already been decided.");
        } else {
            alert = new Alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages()));
        }
        alert.initOwner(ownerWindow());
        alert.showAndWait();
        showReports();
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
