package com.hkust.marketplace;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.repository.AuditRepository;
import com.hkust.marketplace.repository.DealRepository;
import com.hkust.marketplace.repository.ListingRepository;
import com.hkust.marketplace.repository.NotificationRepository;
import com.hkust.marketplace.repository.OfferRepository;
import com.hkust.marketplace.repository.ReportRepository;
import com.hkust.marketplace.repository.ReviewRepository;
import com.hkust.marketplace.repository.UserRepository;
import com.hkust.marketplace.repository.jdbc.JdbcAuditRepository;
import com.hkust.marketplace.repository.jdbc.JdbcDealRepository;
import com.hkust.marketplace.repository.jdbc.JdbcListingRepository;
import com.hkust.marketplace.repository.jdbc.JdbcNotificationRepository;
import com.hkust.marketplace.repository.jdbc.JdbcOfferRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReportRepository;
import com.hkust.marketplace.repository.jdbc.JdbcReviewRepository;
import com.hkust.marketplace.repository.jdbc.JdbcUserRepository;
import com.hkust.marketplace.services.AuthService;
import com.hkust.marketplace.services.ListingService;
import com.hkust.marketplace.services.NotificationService;
import com.hkust.marketplace.services.ReportService;
import com.hkust.marketplace.services.ReviewService;
import com.hkust.marketplace.services.UserService;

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
 * Database database = Database.open("app/data/marketplace.db");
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
    private final OfferRepository offerRepository;
    private final ReviewRepository reviewRepository;
    private final NotificationRepository notificationRepository;
    private final ReportRepository reportRepository;
    private final AuditRepository auditRepository;

    private final AuthService authService;
    private final NotificationService notificationService;
    private final UserService userService;
    private final ListingService listingService;
    private final ReviewService reviewService;
    private final ReportService reportService;

    private AppContext(Database database) {
        this.database = database;

        this.userRepository = new JdbcUserRepository(database);
        this.listingRepository = new JdbcListingRepository(database);
        this.dealRepository = new JdbcDealRepository(database);
        this.offerRepository = new JdbcOfferRepository(database);
        this.reviewRepository = new JdbcReviewRepository(database);
        this.notificationRepository = new JdbcNotificationRepository(database);
        this.reportRepository = new JdbcReportRepository(database);
        this.auditRepository = new JdbcAuditRepository(database);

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
}
