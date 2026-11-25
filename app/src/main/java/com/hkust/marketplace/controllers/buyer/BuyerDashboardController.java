package com.hkust.marketplace.controllers.buyer;

import com.hkust.marketplace.models.ChatMessageKind;
import com.hkust.marketplace.models.ChatThread;
import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.Notification;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.models.Offer;
import com.hkust.marketplace.models.OfferStatus;
import com.hkust.marketplace.models.ReferenceData;
import com.hkust.marketplace.models.Review;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.services.ChatService;
import com.hkust.marketplace.services.DealService;
import com.hkust.marketplace.services.ListingService;
import com.hkust.marketplace.services.NotificationService;
import com.hkust.marketplace.services.PhotoStore;
import com.hkust.marketplace.services.ReportService;
import com.hkust.marketplace.services.ReviewService;
import com.hkust.marketplace.services.ServiceResult;
import com.hkust.marketplace.services.TradeService;
import com.hkust.marketplace.services.UserService;
import com.hkust.marketplace.ui.ChatPane;
import com.hkust.marketplace.ui.DialogService;
import com.hkust.marketplace.utils.SceneManager;
import com.hkust.marketplace.utils.SessionManager;
import com.hkust.marketplace.validation.ReasonValidator;
import javafx.fxml.FXML;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputDialog;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Buyer screens for Task 1: browse, listing detail, offers and chat, deals, history, notifications
 * and profile.
 */
public class BuyerDashboardController {

    private static final DateTimeFormatter POSTED = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm");

    private final ListingService listingService;
    private final NotificationService notificationService;
    private final DealService dealService;
    private final TradeService tradeService;
    private final ChatService chatService;
    private final UserService userService;
    private final ReviewService reviewService;
    private final ReportService reportService;

    @FXML private StackPane contentPane;
    @FXML private Label pageTitle;
    @FXML private Label welcomeLabel;
    @FXML private Button btnBrowse, btnDeals, btnHistory, btnNotifications, btnProfile;

    private Button currentActiveBtn;

    /** Used by a loader without a controller factory. */
    public BuyerDashboardController() {
        this(null, null, null, null, null, null, null, null);
    }

    public BuyerDashboardController(ListingService listingService, NotificationService notificationService,
                                    DealService dealService, TradeService tradeService,
                                    ChatService chatService, UserService userService,
                                    ReviewService reviewService, ReportService reportService) {
        this.listingService = listingService;
        this.notificationService = notificationService;
        this.dealService = dealService;
        this.tradeService = tradeService;
        this.chatService = chatService;
        this.userService = userService;
        this.reviewService = reviewService;
        this.reportService = reportService;
    }

    @FXML
    public void initialize() {
        User user = SessionManager.getCurrentUser();
        if (user != null) {
            welcomeLabel.setText("Hello, " + user.getFullName());
        }
        currentActiveBtn = btnBrowse;
        if (listingService == null || tradeService == null) {
            contentPane.getChildren().setAll(new Label("The database is not connected. Restart the application."));
            return;
        }
        tradeService.settleExpiredBorrows();
        showBrowse();
    }

    private void setActive(Button btn, String title) {
        if (currentActiveBtn != null) {
            currentActiveBtn.getStyleClass().remove("sidebar-btn-active");
        }
        btn.getStyleClass().add("sidebar-btn-active");
        currentActiveBtn = btn;
        pageTitle.setText(title);
    }

    @FXML
    private void showBrowse() {
        setActive(btnBrowse, "Browse Marketplace");
        VBox root = new VBox(12);

        ComboBox<String> category = new ComboBox<>(FXCollections.observableArrayList("All categories"));
        category.getItems().addAll(ReferenceData.CATEGORIES);
        category.getSelectionModel().selectFirst();
        ComboBox<String> type = new ComboBox<>(FXCollections.observableArrayList(
                "All types", "Sell", "Lend", "Giveaway"));
        type.getSelectionModel().selectFirst();
        ComboBox<String> condition = new ComboBox<>(FXCollections.observableArrayList("All conditions"));
        condition.getItems().addAll(ReferenceData.CONDITIONS);
        condition.getSelectionModel().selectFirst();
        TextField minPrice = new TextField();
        minPrice.setPromptText("Min");
        minPrice.setPrefWidth(90);
        TextField maxPrice = new TextField();
        maxPrice.setPromptText("Max");
        maxPrice.setPrefWidth(90);
        acceptAmount(minPrice);
        acceptAmount(maxPrice);
        TextField search = new TextField();
        search.setPromptText("Title or keyword");
        search.setPrefWidth(200);
        ComboBox<String> sort = new ComboBox<>(FXCollections.observableArrayList(
                "Newest", "Price: low to high", "Price: high to low"));
        sort.getSelectionModel().selectFirst();
        Button apply = new Button("Search");
        apply.getStyleClass().addAll("btn-primary", "btn-sm");
        Label error = new Label();
        error.setStyle("-fx-text-fill: #b00020;");

        FlowPane grid = new FlowPane(16, 16);
        grid.setPrefWrapLength(900);
        Runnable refresh = () -> fillBrowse(grid, error, category.getValue(), type.getValue(),
                condition.getValue(), minPrice.getText(), maxPrice.getText(), search.getText(),
                sort.getValue());
        apply.setOnAction(e -> refresh.run());
        search.setOnAction(e -> refresh.run());

        root.getChildren().addAll(new HBox(10,
                new Label("Category"), category, new Label("Type"), type,
                new Label("Condition"), condition),
                new HBox(10, new Label("Price"), minPrice, maxPrice,
                        new Label("Search"), search, new Label("Sort"), sort, apply),
                error, grid);
        show(root);
        refresh.run();
    }

    private void fillBrowse(FlowPane grid, Label error, String category, String type, String condition,
                            String minText, String maxText, String keyword, String sort) {
        grid.getChildren().clear();
        error.setText("");
        Double min = parseAmount(minText);
        Double max = parseAmount(maxText);
        if ((minText != null && !minText.isBlank() && min == null)
                || (maxText != null && !maxText.isBlank() && max == null)) {
            error.setText("Price must be a number greater than or equal to 0.");
            return;
        }
        if (min != null && max != null && min > max) {
            error.setText("Min price must be less than or equal to max price.");
            return;
        }
        List<Listing> rows = new ArrayList<>();
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        for (Listing listing : listingService.liveListings()) {
            if (!"All categories".equals(category) && !category.equals(listing.getCategory())) {
                continue;
            }
            if (!matchesType(type, listing.getType())) {
                continue;
            }
            if (!"All conditions".equals(condition) && !condition.equals(listing.getCondition())) {
                continue;
            }
            if (listing.getType() == ListingType.SELL && listing.getPrice() != null) {
                if (min != null && listing.getPrice() < min) {
                    continue;
                }
                if (max != null && listing.getPrice() > max) {
                    continue;
                }
            }
            if (!needle.isEmpty() && !contains(listing.getTitle(), needle)
                    && !contains(listing.getDescription(), needle)) {
                continue;
            }
            rows.add(listing);
        }
        if ("Price: low to high".equals(sort)) {
            rows.sort(Comparator.comparing(this::sortPrice, Comparator.nullsLast(Comparator.naturalOrder())));
        } else if ("Price: high to low".equals(sort)) {
            rows.sort(Comparator.comparing(this::sortPrice, Comparator.nullsLast(Comparator.reverseOrder())));
        } else {
            rows.sort(Comparator.comparing(Listing::getPostedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        }
        if (rows.isEmpty()) {
            grid.getChildren().add(new Label("No live listings match."));
            return;
        }
        for (Listing listing : rows) {
            grid.getChildren().add(card(listing));
        }
    }

    private VBox card(Listing listing) {
        VBox card = new VBox(6);
        card.getStyleClass().add("card");
        card.setPrefWidth(260);
        card.setPadding(new Insets(12));
        card.getChildren().add(thumbnail(listing, 230, 120));
        Label title = new Label(listing.getTitle());
        title.setStyle("-fx-font-weight: bold; -fx-font-size: 15px;");
        title.setWrapText(true);
        Label seller = new Label(listing.getSellerFullName() == null
                ? "@" + listing.getSellerUsername()
                : listing.getSellerFullName());
        Label meta = new Label(listing.getCategory() + " · " + listing.getTypeDisplay()
                + " · " + listing.getCondition());
        meta.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 12px;");
        Label price = new Label(listing.getPriceDisplay() + " · " + listing.getStatusDisplay());
        Label where = new Label(listing.getMeetupLocation());
        where.setStyle("-fx-text-fill: #5a5a7a; -fx-font-size: 12px;");
        String posted = listing.getPostedAt() == null ? "" : listing.getPostedAt().format(POSTED);
        Label date = new Label(posted);
        date.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 11px;");
        Button open = new Button("View");
        open.getStyleClass().addAll("btn-primary", "btn-sm");
        open.setOnAction(e -> showDetail(listing.getId()));
        card.getChildren().addAll(title, seller, meta, price, where, date, open);
        return card;
    }

    private void showDetail(String listingId) {
        listingService.incrementViewCount(listingId);
        Optional<Listing> found = listingService.find(listingId);
        if (found.isEmpty()) {
            alert(Alert.AlertType.WARNING, "This listing is no longer available.");
            showBrowse();
            return;
        }
        Listing listing = found.get();
        pageTitle.setText(listing.getTitle());
        VBox root = new VBox(12);
        Button back = new Button("Back to browse");
        back.getStyleClass().addAll("btn-outline", "btn-sm");
        back.setOnAction(e -> showBrowse());

        HBox photos = new HBox(8);
        if (listing.getPhotoPaths() == null || listing.getPhotoPaths().isEmpty()) {
            photos.getChildren().add(thumbnail(listing, 160, 120));
        } else {
            int shown = 0;
            for (String path : listing.getPhotoPaths()) {
                if (shown == 6) {
                    break;
                }
                photos.getChildren().add(photo(path, 160, 120));
                shown++;
            }
        }

        User seller = userService == null ? null : userService.find(listing.getSellerUsername()).orElse(null);
        String rating = seller == null
                ? "No rating yet"
                : String.format("Average %.1f (%d)", seller.getAverageRating(), seller.getRatingCount());
        Label facts = new Label(String.join("\n",
                listing.getTypeDisplay() + " · " + listing.getStatusDisplay(),
                "Seller: " + (listing.getSellerFullName() == null ? "" : listing.getSellerFullName())
                        + " (@" + listing.getSellerUsername() + ") · " + rating,
                "Category: " + listing.getCategory() + " · Condition: " + listing.getCondition(),
                "Price: " + listing.getPriceDisplay(),
                "Meet-up: " + listing.getMeetupLocation(),
                "Posted: " + (listing.getPostedAt() == null ? "-" : listing.getPostedAt().format(POSTED)),
                "Views: " + listing.getViewCount(),
                listing.getDescription() == null ? "" : listing.getDescription()));
        facts.setWrapText(true);

        VBox reviews = new VBox(6);
        reviews.getChildren().add(section("Reviews"));
        List<Review> visible = seller == null || reviewService == null
                ? List.of()
                : reviewService.visibleForSeller(seller.getId());
        if (visible.isEmpty()) {
            reviews.getChildren().add(muted("No reviews yet."));
        } else {
            for (Review review : visible) {
                String reply = review.getSellerReply() == null || review.getSellerReply().isBlank()
                        ? ""
                        : "\nSeller: " + review.getSellerReply();
                reviews.getChildren().add(new Label("★".repeat(review.getRating()) + " @"
                        + review.getBuyerUsername() + " — " + review.getComment() + reply));
            }
        }

        HBox actions = new HBox(8);
        if (listing.getStatus() == ListingStatus.LIVE) {
            if (listing.getType() == ListingType.SELL) {
                actions.getChildren().add(action("Make offer", () -> askOffer(listing)));
            } else if (listing.getType() == ListingType.LEND) {
                actions.getChildren().add(action("Request to borrow", () -> askBorrow(listing)));
            } else if (listing.getType() == ListingType.GIVEAWAY) {
                actions.getChildren().add(action("Claim", () -> claim(listing)));
            }
        }
        actions.getChildren().add(action("Report listing", () -> report(listing)));

        root.getChildren().addAll(back, photos, facts, actions, reviews);
        User me = SessionManager.getCurrentUser();
        if (me != null && chatService != null) {
            ServiceResult opened = chatService.openForBuyer(me.getUsername(), listing.getId());
            if (opened.isSuccess()) {
                chatService.threadForBuyer(me.getUsername(), listing.getId()).ifPresent(thread ->
                        root.getChildren().add(ChatPane.create(chatService, me.getUsername(), thread,
                                () -> formalOffer(listing, thread))));
            }
        }
        show(root);
    }

    private void formalOffer(Listing listing, ChatThread thread) {
        if (listing.getType() == ListingType.SELL) {
            askOffer(listing);
        } else if (listing.getType() == ListingType.LEND) {
            askBorrow(listing);
        } else {
            claim(listing);
        }
    }

    private void askOffer(Listing listing) {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Make an offer");
        dialog.setHeaderText(listing.getTitle());
        dialog.setContentText("Your price (HK$):");
        acceptAmount(dialog.getEditor());
        dialog.showAndWait().ifPresent(text -> {
            Double price = parseAmount(text);
            if (price != null && price == 0) {
                price = null;
            }
            if (price == null) {
                alert(Alert.AlertType.WARNING, "Enter a price greater than zero.");
                return;
            }
            User me = SessionManager.getCurrentUser();
            ServiceResult result = tradeService.submitOffer(me.getUsername(), listing.getId(), price);
            if (result.isSuccess()) {
                noteInChat(listing, "Offer: HK$" + price);
                alert(Alert.AlertType.INFORMATION, "Your offer was sent to the seller.");
            } else {
                alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages()));
            }
            showDetail(listing.getId());
        });
    }

    private void askBorrow(Listing listing) {
        DatePicker startDate = new DatePicker(LocalDate.now());
        TextField startTime = new TextField(LocalTime.now().format(CLOCK));
        DatePicker endDate = new DatePicker(LocalDate.now());
        TextField endTime = new TextField(LocalTime.now().plusSeconds(5).format(CLOCK));
        keepDateOrder(startDate, endDate, "Start", "End");
        acceptClock(startTime);
        acceptClock(endTime);
        VBox form = new VBox(8,
                new Label("Start date"), startDate, new Label("Start time (HH:MM:SS)"), startTime,
                new Label("End date"), endDate, new Label("End time (HH:MM:SS)"), endTime,
                muted("The shortest borrow is 5 seconds."));
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION);
        dialog.setTitle("Borrow request");
        dialog.setHeaderText(listing.getTitle());
        dialog.getDialogPane().setContent(form);
        dialog.showAndWait().ifPresent(button -> {
            if (button != javafx.scene.control.ButtonType.OK) {
                return;
            }
            if (startDate.getValue() == null || endDate.getValue() == null) {
                alert(Alert.AlertType.WARNING, "Choose a start date and an end date.");
                return;
            }
            if (!isExactClock(startTime.getText()) || !isExactClock(endTime.getText())) {
                alert(Alert.AlertType.WARNING, "Enter the start and end time as HH:MM:SS.");
                return;
            }
            LocalDateTime start = combine(startDate.getValue(), startTime.getText());
            LocalDateTime end = combine(endDate.getValue(), endTime.getText());
            if (start == null || end == null) {
                alert(Alert.AlertType.WARNING, "Enter the start and end time as HH:MM:SS.");
                return;
            }
            if (!end.isAfter(start)) {
                alert(Alert.AlertType.WARNING, "The end must be after the start.");
                return;
            }
            if (Duration.between(start, end).compareTo(TradeService.MINIMUM_BORROW) < 0) {
                alert(Alert.AlertType.WARNING, "The borrow must last at least 5 seconds.");
                return;
            }
            User me = SessionManager.getCurrentUser();
            ServiceResult result = tradeService.submitBorrow(me.getUsername(), listing.getId(), start, end);
            if (result.isSuccess()) {
                noteInChat(listing, "Borrow request: " + start + " to " + end);
                alert(Alert.AlertType.INFORMATION, "Your borrow request was sent to the seller.");
            } else {
                alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages()));
            }
            showDetail(listing.getId());
        });
    }

    private void claim(Listing listing) {
        User me = SessionManager.getCurrentUser();
        if (me == null) {
            return;
        }
        ServiceResult result = tradeService.claim(me.getUsername(), listing.getId());
        if (result.isSuccess()) {
            noteInChat(listing, "Claimed this giveaway.");
            alert(Alert.AlertType.INFORMATION,
                    "You claimed this item. Mark it complete from My Deals when you have it.");
        } else {
            alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages()));
        }
        showDetail(listing.getId());
    }

    private void noteInChat(Listing listing, String text) {
        User me = SessionManager.getCurrentUser();
        if (me == null || chatService == null) {
            return;
        }
        if (!chatService.openForBuyer(me.getUsername(), listing.getId()).isSuccess()) {
            return;
        }
        chatService.threadForBuyer(me.getUsername(), listing.getId()).ifPresent(thread ->
                chatService.post(me.getUsername(), thread.getId(), text, ChatMessageKind.OFFER));
    }

    private void report(Listing listing) {
        User me = SessionManager.getCurrentUser();
        if (me == null || reportService == null) {
            return;
        }
        Optional<String> reason = DialogService.promptReason(contentPane.getScene() == null
                        ? null : contentPane.getScene().getWindow(),
                "Report listing", "Why are you reporting this listing?", ReasonValidator.MAX_LENGTH);
        reason.ifPresent(text -> done(reportService.report(me.getUsername(), listing.getId(), text),
                "Your report was sent to an administrator.", () -> showDetail(listing.getId())));
    }

    @FXML
    private void showMyDeals() {
        setActive(btnDeals, "My Deals");
        tradeService.settleExpiredBorrows();
        User me = SessionManager.getCurrentUser();
        VBox root = new VBox(10);
        if (me == null) {
            root.getChildren().add(muted("Sign in to see your deals."));
            show(root);
            return;
        }
        boolean any = false;
        for (Offer offer : tradeService.offersForBuyer(me.getId())) {
            if (!offer.getStatus().isOpen()) {
                continue;
            }
            any = true;
            root.getChildren().add(offerRow(offer));
        }
        for (Deal deal : dealService.forUser(me.getId())) {
            if (!me.getId().equals(deal.getBuyerId())) {
                continue;
            }
            any = true;
            root.getChildren().add(dealRow(deal));
        }
        if (!any) {
            root.getChildren().add(muted("You have no requests or deals yet."));
        }
        show(root);
    }

    private HBox offerRow(Offer offer) {
        String extra = offer.getKind() == ListingType.SELL
                ? "HK$" + offer.getPrice()
                : (offer.getBorrowEndAt() == null ? "" : "until " + offer.getBorrowEndAt());
        HBox row = row(offer.getListingTitle(), "@" + offer.getSellerUsername(),
                offer.getKind() == null ? "" : offer.getKind().getLabel(),
                offer.getStatus().getLabel() + " " + extra);
        row.getChildren().add(action("Open", () -> showDetail(offer.getListingId())));
        if (offer.getStatus() == OfferStatus.COUNTERED) {
            row.getChildren().add(action("Accept counter", () -> {
                User me = SessionManager.getCurrentUser();
                done(tradeService.accept(me.getUsername(), offer.getId()),
                        "You accepted the counter.", this::showMyDeals);
            }));
        }
        row.getChildren().add(action("Withdraw", () -> {
            User me = SessionManager.getCurrentUser();
            done(tradeService.withdraw(me.getUsername(), offer.getId()),
                    "The request was withdrawn.", this::showMyDeals);
        }));
        return row;
    }

    private HBox dealRow(Deal deal) {
        String due = deal.getReturnDueAt() == null ? "" : "Due " + deal.getReturnDueAt().format(STAMP);
        HBox row = row(deal.getListingTitle(), "@" + deal.getSellerUsername(),
                historyType(deal.getDealType()), deal.getStatus().getLabel() + " " + due);
        row.getChildren().add(action("Open", () -> showDetail(deal.getListingId())));
        if (deal.getStatus() == DealStatus.IN_PROGRESS && deal.getDealType() == ListingType.LEND) {
            row.getChildren().add(action("Return", () -> {
                User me = SessionManager.getCurrentUser();
                done(tradeService.returnItem(me.getUsername(), deal.getId()),
                        "The item was returned.", this::showMyDeals);
            }));
        }
        if (deal.getStatus() == DealStatus.IN_PROGRESS && deal.getDealType() != ListingType.LEND) {
            row.getChildren().add(action("Mark complete", () -> completeAndRate(deal)));
        }
        if ((deal.getStatus() == DealStatus.COMPLETED || deal.getStatus() == DealStatus.RETURNED)
                && !deal.isRated()) {
            row.getChildren().add(action("Rate seller", () -> askRating(deal)));
        }
        return row;
    }

    private void completeAndRate(Deal deal) {
        User me = SessionManager.getCurrentUser();
        ServiceResult result = tradeService.markComplete(me.getUsername(), deal.getId());
        if (!result.isSuccess()) {
            alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages()));
            return;
        }
        alert(Alert.AlertType.INFORMATION, "The deal is complete. Please rate the seller.");
        Deal finished = dealService.find(deal.getId()).orElse(deal);
        askRating(finished);
    }

    private void askRating(Deal deal) {
        ComboBox<Integer> stars = new ComboBox<>(FXCollections.observableArrayList(1, 2, 3, 4, 5));
        stars.getSelectionModel().select(4);
        TextArea comment = new TextArea();
        comment.setPromptText("Write your review");
        comment.setPrefRowCount(3);
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION);
        dialog.setTitle("Rate seller");
        dialog.setHeaderText(deal.getListingTitle());
        dialog.getDialogPane().setContent(new VBox(8, new Label("Stars"), stars, comment));
        dialog.showAndWait().ifPresent(button -> {
            if (button != javafx.scene.control.ButtonType.OK || stars.getValue() == null) {
                showMyDeals();
                return;
            }
            User me = SessionManager.getCurrentUser();
            done(tradeService.rateSeller(me.getUsername(), deal.getId(), stars.getValue(), comment.getText()),
                    "Your review was saved.", this::showMyDeals);
        });
    }

    @FXML
    private void showHistory() {
        setActive(btnHistory, "Deal History");
        DatePicker from = new DatePicker();
        from.setPromptText("From");
        DatePicker to = new DatePicker();
        to.setPromptText("To");
        keepDateOrder(from, to, "From", "To");
        ComboBox<String> category = new ComboBox<>(FXCollections.observableArrayList("All categories"));
        category.getItems().addAll(ReferenceData.CATEGORIES);
        category.getSelectionModel().selectFirst();
        TextField search = new TextField();
        search.setPromptText("Title or seller");
        Button apply = new Button("Filter");
        apply.getStyleClass().addAll("btn-primary", "btn-sm");
        VBox rows = new VBox(8);
        Runnable refresh = () -> fillHistory(rows, from.getValue(), to.getValue(),
                category.getValue(), search.getText());
        apply.setOnAction(e -> refresh.run());
        VBox root = new VBox(10, new HBox(8, new Label("From"), from, new Label("To"), to,
                category, search, apply), rows);
        show(root);
        refresh.run();
    }

    private void fillHistory(VBox rows, LocalDate from, LocalDate to, String category, String keyword) {
        rows.getChildren().clear();
        User me = SessionManager.getCurrentUser();
        if (me == null) {
            rows.getChildren().add(muted("Sign in to see your history."));
            return;
        }
        if (from != null && to != null && from.isAfter(to)) {
            rows.getChildren().add(muted("From must be on or before To."));
            return;
        }
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        boolean any = false;
        for (Deal deal : dealService.forUser(me.getId())) {
            if (!me.getId().equals(deal.getBuyerId())) {
                continue;
            }
            if (deal.getStatus() != DealStatus.COMPLETED && deal.getStatus() != DealStatus.RETURNED) {
                continue;
            }
            LocalDate when = deal.getCompletedAt() != null
                    ? deal.getCompletedAt().toLocalDate()
                    : (deal.getCreatedAt() == null ? null : deal.getCreatedAt().toLocalDate());
            if (from != null && (when == null || when.isBefore(from))) {
                continue;
            }
            if (to != null && (when == null || when.isAfter(to))) {
                continue;
            }
            Listing listing = listingService.find(deal.getListingId()).orElse(null);
            String listingCategory = listing == null ? "" : listing.getCategory();
            if (!"All categories".equals(category) && !category.equals(listingCategory)) {
                continue;
            }
            if (!needle.isEmpty() && !contains(deal.getListingTitle(), needle)
                    && !contains(deal.getSellerUsername(), needle)) {
                continue;
            }
            any = true;
            rows.getChildren().add(row(
                    deal.getListingTitle(),
                    "@" + deal.getSellerUsername(),
                    when == null ? "-" : when.toString(),
                    historyType(deal.getDealType()) + " · " + deal.getStatus().getLabel()));
        }
        if (!any) {
            rows.getChildren().add(muted("No completed deals match."));
        }
    }

    @FXML
    private void showNotifications() {
        setActive(btnNotifications, "Notification Board");
        ComboBox<String> filter = new ComboBox<>(FXCollections.observableArrayList("All"));
        for (NotificationCategory category : NotificationCategory.values()) {
            filter.getItems().add(category.getLabel());
        }
        filter.getSelectionModel().selectFirst();
        VBox list = new VBox(8);
        Runnable refresh = () -> fillNotifications(list, filter.getValue());
        filter.setOnAction(e -> refresh.run());
        VBox root = new VBox(10, filter, list);
        show(root);
        refresh.run();
        User me = SessionManager.getCurrentUser();
        if (me != null && notificationService != null) {
            notificationService.markAllRead(me.getUsername());
        }
    }

    private void fillNotifications(VBox list, String categoryLabel) {
        list.getChildren().clear();
        User me = SessionManager.getCurrentUser();
        if (me == null || notificationService == null) {
            list.getChildren().add(muted("No notifications yet."));
            return;
        }
        List<Notification> notes = notificationService.forUser(me.getUsername());
        if (notes.isEmpty()) {
            list.getChildren().add(muted("No notifications yet."));
            return;
        }
        boolean any = false;
        for (Notification note : notes) {
            if (!"All".equals(categoryLabel) && (note.getCategory() == null
                    || !categoryLabel.equals(note.getCategory().getLabel()))) {
                continue;
            }
            any = true;
            VBox item = new VBox(4);
            item.getStyleClass().add("notif-item");
            Label title = new Label(note.getTitle());
            title.setStyle("-fx-font-weight: bold;");
            Label body = new Label(note.getMessage());
            body.setWrapText(true);
            String when = note.getTimestamp() == null ? "" : note.getTimestamp().format(STAMP);
            Label meta = new Label(note.getCategoryLabel() + " · " + when);
            meta.setStyle("-fx-text-fill: #9aa0b0; -fx-font-size: 11px;");
            item.getChildren().addAll(title, body, meta);
            if ("listing".equals(note.getTargetType()) && note.getTargetId() != null) {
                Button open = new Button("Open listing");
                open.getStyleClass().addAll("btn-outline", "btn-sm");
                String id = note.getTargetId();
                open.setOnAction(e -> showDetail(id));
                item.getChildren().add(open);
            }
            list.getChildren().add(item);
        }
        if (!any) {
            list.getChildren().add(muted("No notifications in this category."));
        }
    }

    @FXML
    private void showProfile() {
        setActive(btnProfile, "Manage Profile");
        User user = SessionManager.getCurrentUser();
        VBox form = new VBox(10);
        form.getStyleClass().add("card");
        form.setPadding(new Insets(16));
        form.setMaxWidth(420);
        TextField name = new TextField(user == null ? "" : user.getFullName());
        PasswordField current = new PasswordField();
        current.setPromptText("Current password, required when changing it");
        PasswordField next = new PasswordField();
        next.setPromptText("New password");
        PasswordField confirm = new PasswordField();
        confirm.setPromptText("Confirm new password");
        String hall = user == null || user.getResidenceHall() == null ? "Not set" : user.getResidenceHall();
        Button save = new Button("Save");
        save.getStyleClass().add("btn-primary");
        save.setOnAction(e -> saveProfile(name.getText(), current.getText(), next.getText(), confirm.getText()));
        form.getChildren().addAll(section("Edit your profile"),
                new Label("Full name"), name,
                new Label("Current password"), current,
                new Label("New password"), next,
                new Label("Confirm password"), confirm,
                muted("Residence: " + hall),
                muted("Password: at least 8 characters, with an uppercase letter, a lowercase letter and a digit."),
                save);
        show(form);
    }

    private void saveProfile(String name, String current, String next, String confirm) {
        User user = SessionManager.getCurrentUser();
        if (user == null || userService == null) {
            return;
        }
        ServiceResult result = userService.updateOwnProfile(user.getUsername(), current, name, next, confirm);
        if (!result.isSuccess()) {
            alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages()));
            return;
        }
        userService.find(user.getUsername()).ifPresent(updated -> {
            SessionManager.login(updated);
            welcomeLabel.setText("Hello, " + updated.getFullName());
        });
        alert(Alert.AlertType.INFORMATION, "Your profile was updated.");
        showProfile();
    }

    @FXML
    private void logout() {
        SessionManager.logout();
        SceneManager.showWelcome();
    }

    private void done(ServiceResult result, String success, Runnable after) {
        if (result.isSuccess()) {
            alert(Alert.AlertType.INFORMATION, success);
        } else {
            alert(Alert.AlertType.WARNING, String.join("\n", result.getMessages()));
        }
        after.run();
    }

    private static void alert(Alert.AlertType type, String message) {
        new Alert(type, message).showAndWait();
    }

    private void show(Node content) {
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent;");
        contentPane.getChildren().setAll(scroll);
    }

    private Button action(String label, Runnable handler) {
        Button button = new Button(label);
        button.getStyleClass().addAll("btn-outline", "btn-sm");
        button.setOnAction(e -> handler.run());
        return button;
    }

    private static HBox row(String title, String seller, String type, String status) {
        HBox row = new HBox(12);
        row.getStyleClass().add("card");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(12));
        VBox text = new VBox(2, bold(title), muted(seller + " · " + type + " · " + status));
        HBox.setHgrow(text, Priority.ALWAYS);
        row.getChildren().add(text);
        return row;
    }

    private static Label section(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("section-title");
        return label;
    }

    private static Label bold(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-weight: bold;");
        return label;
    }

    private static Label muted(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle("-fx-text-fill: #5a5a7a;");
        return label;
    }

    private Node thumbnail(Listing listing, double width, double height) {
        if (listing.getPhotoPaths() != null && !listing.getPhotoPaths().isEmpty()) {
            return photo(listing.getPhotoPaths().get(0), width, height);
        }
        return emptyPhoto(width, height);
    }

    /** Every photo sits in the same frame. The picture keeps its ratio inside that frame. */
    private Node photo(String relative, double width, double height) {
        StackPane frame = new StackPane();
        frame.setMinSize(width, height);
        frame.setPrefSize(width, height);
        frame.setMaxSize(width, height);
        frame.setStyle("-fx-background-color: #e8eaf0;");
        try {
            Path path = PhotoStore.resolve(relative);
            if (path != null && Files.exists(path)) {
                Image image = new Image(path.toUri().toString());
                if (!image.isError()) {
                    ImageView view = new ImageView(image);
                    view.setFitWidth(width);
                    view.setFitHeight(height);
                    view.setPreserveRatio(true);
                    view.setSmooth(true);
                    frame.getChildren().add(view);
                    return frame;
                }
            }
        } catch (RuntimeException ignored) {
            // A missing or unreadable file is shown as an empty frame.
        }
        frame.getChildren().add(emptyPhoto(width, height));
        return frame;
    }

    private static Label emptyPhoto(double width, double height) {
        Label label = new Label("No photo");
        label.setMinSize(width, height);
        label.setAlignment(Pos.CENTER);
        label.setStyle("-fx-background-color: #e8eaf0; -fx-text-fill: #9aa0b0;");
        return label;
    }

    private static boolean matchesType(String selected, ListingType type) {
        if ("All types".equals(selected) || type == null) {
            return "All types".equals(selected) || type != null;
        }
        return switch (selected) {
            case "Sell" -> type == ListingType.SELL;
            case "Lend" -> type == ListingType.LEND;
            case "Giveaway" -> type == ListingType.GIVEAWAY;
            default -> true;
        };
    }

    private Double sortPrice(Listing listing) {
        return listing.getType() == ListingType.SELL ? listing.getPrice() : null;
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }

    /** A price being typed stops at five digits before the decimal point. */
    private static void acceptAmount(TextField field) {
        field.setTextFormatter(new TextFormatter<>(change -> {
            String next = change.getControlNewText();
            if (next.isEmpty() || !next.matches("\\d*(\\.\\d*)?")) {
                return change;
            }
            String whole = next.split("\\.", -1)[0];
            return whole.length() <= 5 ? change : null;
        }));
    }

    /** A clock box accepts only a prefix of HH:MM:SS, so letters and impossible times cannot be typed. */
    private static void acceptClock(TextField field) {
        field.setTextFormatter(new TextFormatter<>(change ->
                isClockPrefix(change.getControlNewText()) ? change : null));
    }

    private static boolean isClockPrefix(String text) {
        return text.isEmpty()
                || text.matches("[0-2]")
                || text.matches("(?:[01]\\d|2[0-3])")
                || text.matches("(?:[01]\\d|2[0-3]):")
                || text.matches("(?:[01]\\d|2[0-3]):[0-5]")
                || text.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")
                || text.matches("(?:[01]\\d|2[0-3]):[0-5]\\d:")
                || text.matches("(?:[01]\\d|2[0-3]):[0-5]\\d:[0-5]")
                || text.matches("(?:[01]\\d|2[0-3]):[0-5]\\d:[0-5]\\d");
    }

    private static boolean isExactClock(String text) {
        return text != null && text.matches("(?:[01]\\d|2[0-3]):[0-5]\\d:[0-5]\\d");
    }

    private static void keepDateOrder(DatePicker start, DatePicker end, String startName, String endName) {
        start.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(!empty && end.getValue() != null && date.isAfter(end.getValue()));
            }
        });
        end.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(!empty && start.getValue() != null && date.isBefore(start.getValue()));
            }
        });
        start.valueProperty().addListener((obs, previous, value) -> {
            if (value != null && end.getValue() != null && value.isAfter(end.getValue())) {
                start.setValue(previous);
                alert(Alert.AlertType.WARNING, startName + " must be on or before " + endName + ".");
            }
        });
        end.valueProperty().addListener((obs, previous, value) -> {
            if (value != null && start.getValue() != null && value.isBefore(start.getValue())) {
                end.setValue(previous);
                alert(Alert.AlertType.WARNING, endName + " must be on or after " + startName + ".");
            }
        });
    }

    private static Double parseAmount(String text) {
        if (text == null || text.isBlank() || !text.trim().matches("\\d+(\\.\\d+)?")) {
            return null;
        }
        try {
            double value = Double.parseDouble(text.trim());
            if (Double.isNaN(value) || Double.isInfinite(value) || value < 0) {
                return null;
            }
            return value;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static LocalDateTime combine(LocalDate date, String timeText) {
        if (date == null || timeText == null || timeText.isBlank()) {
            return null;
        }
        if (!isExactClock(timeText.trim())) {
            return null;
        }
        try {
            LocalTime time = LocalTime.parse(timeText.trim(), CLOCK);
            return LocalDateTime.of(date, time);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static String historyType(ListingType type) {
        if (type == ListingType.SELL) {
            return "Bought";
        }
        if (type == ListingType.LEND) {
            return "Borrowed";
        }
        if (type == ListingType.GIVEAWAY) {
            return "Received";
        }
        return "-";
    }
}
