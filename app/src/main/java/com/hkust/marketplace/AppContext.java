package com.hkust.marketplace;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.repository.AuditRepository;
import com.hkust.marketplace.repository.ChatRepository;
import com.hkust.marketplace.repository.DealRepository;
import com.hkust.marketplace.repository.DealStatusHistoryRepository;
import com.hkust.marketplace.repository.ListingRepository;
import com.hkust.marketplace.repository.NotificationRepository;
import com.hkust.marketplace.repository.OfferRepository;
import com.hkust.marketplace.repository.ReportRepository;
import com.hkust.marketplace.repository.ReviewRepository;
import com.hkust.marketplace.repository.UserRepository;
import com.hkust.marketplace.repository.jdbc.JdbcAuditRepository;
import com.hkust.marketplace.repository.jdbc.JdbcChatRepository;
import com.hkust.marketplace.repository.jdbc.JdbcDealRepository;
import com.hkust.marketplace.repository.jdbc.JdbcDealStatusHistoryRepository;
import com.hkust.marketplace.repository.jdbc.JdbcListingRepository;
import com.hkust.marketplace.repository.jdbc.JdbcNotificationRepository;
import com.hkust.marketplace.repository.jdbc.JdbcOfferRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReportRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReviewRepository;
import com.hkust.marketplace.repository.jdbc.JdbcUserRepository;
import com.hkust.marketplace.controllers.admin.AdminDashboardController;
import com.hkust.marketplace.controllers.admin.AdminLoginController;
import com.hkust.marketplace.controllers.buyer.BuyerDashboardController;
import com.hkust.marketplace.controllers.buyer.BuyerLoginController;
import com.hkust.marketplace.controllers.buyer.BuyerRegisterController;
import com.hkust.marketplace.controllers.seller.SellerDashboardController;
import com.hkust.marketplace.controllers.seller.SellerLoginController;
import com.hkust.marketplace.controllers.seller.SellerRegisterController;
import com.hkust.marketplace.services.AuthService;
import com.hkust.marketplace.services.ChatService;
import com.hkust.marketplace.services.DealService;
import com.hkust.marketplace.services.ListingService;
import com.hkust.marketplace.services.NotificationService;
import com.hkust.marketplace.services.ReportService;
import com.hkust.marketplace.services.ReviewService;
import com.hkust.marketplace.services.TradeService;
import com.hkust.marketplace.services.UserService;

import java.lang.reflect.Constructor;
import java.util.Objects;

/**
 * The composition root: the one place where the layers are put together (9.5.1).
 *
 * <p>Every class below the controllers takes what it needs through its constructor and never looks
 * anything up for itself. That is what makes a service testable against an in-memory database with
 * three lines, and it is why there is no static singleton anywhere in the data layer (9.2.1). The
 * cost is that somebody has to write the wiring down once — that is this class.
 *
 * <p>The shape it assembles is
 * {@code controllers → services → repository interfaces → JDBC implementations → SQLite}. Each
 * repository is built once and shared: they hold no state beyond the database they were given, so
 * one instance per table is enough, and sharing them keeps a service's transaction visible to every
 * repository it calls (9.5.9).
 *
 * <p>Typical use:
 * <pre>{@code
 * Database database = Database.open("data/marketplace.db");
 * new SchemaInitializer(database).migrate();
 * AppContext context = AppContext.wire(database);
 * ...
 * context.stop();
 * }</pre>
 *
 * <p>This class holds no business rule of its own. Its only job is to decide what is constructed
 * with what.
 */
public final class AppContext {

    private final Database database;

    private final UserRepository userRepository;
    private final ListingRepository listingRepository;
    private final DealRepository dealRepository;
    private final DealStatusHistoryRepository dealStatusHistoryRepository;
    private final OfferRepository offerRepository;
    private final ReviewRepository reviewRepository;
    private final NotificationRepository notificationRepository;
    private final ReportRepository reportRepository;
    private final AuditRepository auditRepository;
    private final ChatRepository chatRepository;

    private final AuthService authService;
    private final NotificationService notificationService;
    private final UserService userService;
    private final ListingService listingService;
    private final ReviewService reviewService;
    private final ReportService reportService;
    private final DealService dealService;
    private final TradeService tradeService;
    private final ChatService chatService;

    private AppContext(Database database) {
        this.database = database;

        this.userRepository = new JdbcUserRepository(database);
        this.listingRepository = new JdbcListingRepository(database);
        this.dealRepository = new JdbcDealRepository(database);
        this.dealStatusHistoryRepository = new JdbcDealStatusHistoryRepository(database);
        this.offerRepository = new JdbcOfferRepository(database);
        this.reviewRepository = new JdbcReviewRepository(database);
        this.notificationRepository = new JdbcNotificationRepository(database);
        this.reportRepository = new JdbcReportRepository(database);
        this.auditRepository = new JdbcAuditRepository(database);
        this.chatRepository = new JdbcChatRepository(database);

        this.authService = new AuthService(userRepository);
        this.notificationService = new NotificationService(notificationRepository);
        this.userService = new UserService(database, userRepository, listingRepository, dealRepository,
                offerRepository, auditRepository, notificationService);
        this.listingService = new ListingService(database, listingRepository, offerRepository,
                dealRepository, reportRepository, userRepository, notificationService);
        this.reviewService = new ReviewService(database, reviewRepository, userRepository,
                notificationService);
        this.reportService = new ReportService(reportRepository, listingRepository, userRepository,
                listingService, notificationService);
        this.dealService = new DealService(database, dealRepository, dealStatusHistoryRepository);
        this.tradeService = new TradeService(database, userRepository, listingRepository, offerRepository,
                dealRepository, dealStatusHistoryRepository, reviewRepository, reviewService,
                notificationService);
        this.chatService = new ChatService(userRepository, listingRepository, chatRepository,
                notificationService);
    }

    /**
     * Builds every repository and service over an open database.
     *
     * <p>The schema is expected to be in place already: the caller runs the migration first
     * (9.6.2), because whether a fresh database also needs seeding is a decision that belongs to
     * start-up, not to wiring.
     *
     * @param database an open database; the context borrows it and does not open one of its own
     * @return the wired context; the caller owns it and must call {@link #stop()}
     */
    public static AppContext wire(Database database) {
        Objects.requireNonNull(database, "database");
        return new AppContext(database);
    }

    /**
     * Builds a controller with the services it needs (9.6.1).
     *
     * <p>{@code SceneManager} hands this method to the FXML loader, so every screen the loader
     * constructs goes through it. It answers one question: given a controller type, what should the
     * screen be given? The screens that read data are built with their services; the rest fall back
     * to the no-argument constructor they already had, which is what keeps the pages this round does
     * not touch working without being rewritten.
     *
     * <p>No query runs here. The loader calls this method for every screen it loads, so reading the
     * database in it would run a query per page open, and the fields annotated with
     * {@code @FXML} are filled in after the constructor returns — anything that has to happen on
     * load belongs in the controller's {@code initialize()}.
     *
     * @param type the controller class the loader is about to build
     * @return an instance of that class; never null
     * @throws IllegalArgumentException when the class has no constructor this method can use, which
     *                                  is a wiring mistake rather than a data error
     */
    public Object controller(Class<?> type) {
        Objects.requireNonNull(type, "type");
        if (type == AdminLoginController.class) {
            return new AdminLoginController(authService);
        }
        if (type == AdminDashboardController.class) {
            return new AdminDashboardController(userService, listingService, reviewService,
                    reportService, notificationService, dealService);
        }
        if (type == BuyerLoginController.class) {
            return new BuyerLoginController(authService);
        }
        if (type == SellerLoginController.class) {
            return new SellerLoginController(authService);
        }
        if (type == BuyerRegisterController.class) {
            return new BuyerRegisterController(userService);
        }
        if (type == SellerRegisterController.class) {
            return new SellerRegisterController(userService);
        }
        if (type == BuyerDashboardController.class) {
            return new BuyerDashboardController(listingService, notificationService, dealService,
                    tradeService, chatService, userService, reviewService, reportService);
        }
        if (type == SellerDashboardController.class) {
            return new SellerDashboardController(listingService, reviewService, notificationService,
                    userService, tradeService, chatService);
        }
        try {
            Constructor<?> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (NoSuchMethodException e) {
            throw new IllegalArgumentException("No way to build " + type.getName()
                    + ": add it to AppContext.controller(Class) or give it a no-argument"
                    + " constructor.", e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not build " + type.getName() + ".", e);
        }
    }

    /**
     * Closes the database this context was built over.
     *
     * <p>Called from the application's stop hook, so a run ends with the SQLite file closed and its
     * write-ahead log merged rather than left behind.
     */
    public void stop() {
        database.close();
    }

    /** The database every repository was built over. */
    public Database database() {
        return database;
    }

    /** Sign-in rules shared by the three portals. */
    public AuthService authService() {
        return authService;
    }

    /** Sending and reading the notification board. */
    public NotificationService notificationService() {
        return notificationService;
    }

    /** Creating, editing, deactivating and deleting accounts. */
    public UserService userService() {
        return userService;
    }

    /** Submitting, reviewing, taking down and deleting listings. */
    public ListingService listingService() {
        return listingService;
    }

    /** Hiding and restoring reviews, and the seller average they feed. */
    public ReviewService reviewService() {
        return reviewService;
    }

    /** Filing, dismissing and acting on buyers' reports. */
    public ReportService reportService() {
        return reportService;
    }

    /** Reading the trading record. */
    public DealService dealService() {
        return dealService;
    }

    /** Buyer offers, claims, returns and reviews. */
    public TradeService tradeService() {
        return tradeService;
    }

    /** Buyer-seller chat on a listing. */
    public ChatService chatService() {
        return chatService;
    }
}
