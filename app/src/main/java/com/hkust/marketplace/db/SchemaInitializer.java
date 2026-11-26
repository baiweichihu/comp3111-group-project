package com.hkust.marketplace.db;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

/**
 * Brings a database file up to the current schema by running numbered migration steps.
 *
 * <p>The schema version lives in SQLite's own {@code PRAGMA user_version}, which is an integer kept
 * in the database header: it needs no table of its own, it is read without a query against the
 * schema, and it is written inside the same transaction as the DDL it describes, so a half-applied
 * upgrade leaves the version behind and the next start-up retries the whole step.
 *
 * <p>Every step is written with {@code IF NOT EXISTS} as well as the version check. The version
 * check is what skips finished steps; {@code IF NOT EXISTS} is what keeps a step from failing
 * halfway through on a database that was created by an earlier attempt, since SQLite's DDL is
 * transactional but a rolled-forward file on disk is still possible after a crash.
 *
 * <p>Version 1 holds every table of 9.3 as well as {@code id_sequence} (9.2.5). Version 2 adds
 * {@code deal_status_history} (9.12): a deal row can only say what its status is now, while the
 * record of 3.5 has to show the states the trade passed through and when each of them began.
 * Version 3 adds buyer-seller chat and the precise borrow window. Version 4 stores seller review
 * flags and their reasons.
 *
 * <p>Column types are chosen for SQLite rather than for a general SQL database; the reasons are
 * written up in {@code data-layer-schema-design.md} outside the repository. In short: text keys keep
 * the identifier forms the demo data uses ({@code L101}), enumerations are stored by {@code name()},
 * timestamps are ISO-8601 text because SQLite has no date type, and every enumeration is fenced by a
 * {@code CHECK} so that a typo cannot enter the file.
 */
public final class SchemaInitializer {

    /** The schema version this build expects; raising it means adding a step to {@link #applyVersion}. */
    public static final int SCHEMA_VERSION = 4;

    private final Database database;

    /**
     * @param database the database to migrate
     */
    public SchemaInitializer(Database database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    /**
     * Runs every step the database is missing, each in its own transaction.
     *
     * <p>Does nothing when the database is already current, so it is safe to call on every start-up
     * (9.6.2). Refuses a file written by a newer build: the file may hold columns this code cannot
     * read, and silently continuing would fail later with a driver message instead of a clear one.
     *
     * @throws DataAccessException if the version cannot be read, a step fails, or the file is newer
     */
    public void migrate() {
        int current = readVersion();
        if (current > SCHEMA_VERSION) {
            throw new DataAccessException("The database was created by a newer version of the "
                    + "programme (schema " + current + ", this build understands " + SCHEMA_VERSION
                    + "). Delete the database file to start over.");
        }
        for (int target = current + 1; target <= SCHEMA_VERSION; target++) {
            int step = target;
            database.inTransaction(connection -> applyVersion(connection, step));
        }
    }

    /**
     * The schema version recorded in the file.
     *
     * @return 0 for a file that has never been migrated
     * @throws DataAccessException if the pragma cannot be read
     */
    public int version() {
        return readVersion();
    }

    private int readVersion() {
        try (Statement statement = database.connection().createStatement();
             ResultSet rows = statement.executeQuery("PRAGMA user_version")) {
            return rows.next() ? rows.getInt(1) : 0;
        } catch (SQLException e) {
            throw DataAccessException.wrap("Could not read the database schema version", e);
        }
    }

    private void applyVersion(Connection connection, int version) throws SQLException {
        switch (version) {
            case 1 -> createVersionOne(connection);
            case 2 -> createVersionTwo(connection);
            case 3 -> createVersionThree(connection);
            case 4 -> createVersionFour(connection);
            default -> throw new DataAccessException(
                    "No migration step is defined for schema version " + version + ".");
        }
        writeVersion(connection, version);
    }

    /* Version 1: every table, one method per table so that the DDL of one table reads as a unit and
     * a later table is added by adding a call. */
    private void createVersionOne(Connection connection) throws SQLException {
        createIdSequence(connection);
        createUsers(connection);
        createListings(connection);
        createListingPhotos(connection);
        createDeals(connection);
        createOffers(connection);
        createReviews(connection);
        createNotifications(connection);
        createListingReports(connection);
        createAuditEntries(connection);
        createIndexes(connection);
    }

    /* Version 2. Only the tables a later step adds belong here; anything that existed in version 1 is
     * left to the step that created it, because a file already at version 1 has those rows. */
    private void createVersionTwo(Connection connection) throws SQLException {
        createDealStatusHistory(connection);
    }

    /* Version 3. Chat is part of the buyer listing screen (Task 1.5): one thread per buyer per
     * listing, and every message kept so the thread can be searched later. The borrow window is
     * stored to the second because the shortest borrow the brief allows is 5 seconds, which a
     * calendar date cannot express. Columns are added only when missing so a retried step, whose
     * version was not yet written, does not fail on a column it already created. */
    private void createVersionThree(Connection connection) throws SQLException {
        addColumnIfMissing(connection, "offers", "borrow_start_at", "TEXT");
        addColumnIfMissing(connection, "offers", "borrow_end_at", "TEXT");
        addColumnIfMissing(connection, "deals", "return_due_at", "TEXT");
        createChat(connection);
    }

    /* Version 4: a seller may flag a review once with a reason; the flag is kept on the review
     * because the moderation notification points directly to that record. Columns are added only
     * when missing so a retried migration remains safe. */
    private void createVersionFour(Connection connection) throws SQLException {
        addColumnIfMissing(connection, "reviews", "flagged",
                "INTEGER NOT NULL DEFAULT 0 CHECK (flagged IN (0, 1))");
        addColumnIfMissing(connection, "reviews", "flag_reason", "TEXT");
    }

    private void createChat(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS chat_threads (
                    id              TEXT PRIMARY KEY,
                    listing_id      TEXT NOT NULL,
                    listing_title   TEXT,
                    buyer_id        TEXT,
                    buyer_username  TEXT NOT NULL,
                    seller_id       TEXT,
                    seller_username TEXT NOT NULL,
                    created_at      TEXT NOT NULL
                )
                """);
        execute(connection, """
                CREATE TABLE IF NOT EXISTS chat_messages (
                    id              TEXT PRIMARY KEY,
                    thread_id       TEXT NOT NULL,
                    sender_username TEXT NOT NULL,
                    body            TEXT NOT NULL,
                    sent_at         TEXT NOT NULL,
                    kind            TEXT NOT NULL CHECK (kind IN ('TEXT', 'OFFER'))
                )
                """);
        execute(connection,
                "CREATE UNIQUE INDEX IF NOT EXISTS chat_one_thread"
                        + " ON chat_threads(listing_id, buyer_id)");
        execute(connection,
                "CREATE INDEX IF NOT EXISTS chat_messages_thread"
                        + " ON chat_messages(thread_id, sent_at)");
    }

    private void addColumnIfMissing(Connection connection, String table, String column,
                                    String definition) throws SQLException {
        if (!hasColumn(connection, table, column)) {
            execute(connection, "ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }

    private boolean hasColumn(Connection connection, String table, String column) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rows.next()) {
                if (column.equalsIgnoreCase(rows.getString("name"))) {
                    return true;
                }
            }
        }
        return false;
    }

    /* 9.2.5 One row per identifier sequence. */
    private void createIdSequence(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS id_sequence (
                    name       TEXT    PRIMARY KEY,
                    next_value INTEGER NOT NULL CHECK (next_value >= 1)
                )
                """);
    }

    /* 9.3.1 Accounts of all three roles. username is the login name and stays unique, but it is not
     * the key: BR-27 lets a deleted name be registered again, so records are tied to id (9.3.12).
     * average_rating and rating_count are a copy of what reviews says, kept because the user list
     * shows them for every row; ReviewService maintains them when a review is hidden or restored. */
    private void createUsers(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS users (
                    id               TEXT    PRIMARY KEY,
                    username         TEXT    NOT NULL UNIQUE,
                    full_name        TEXT    NOT NULL,
                    password_hash    TEXT    NOT NULL,
                    role             TEXT    NOT NULL CHECK (role IN ('BUYER', 'SELLER', 'ADMIN')),
                    residence_hall   TEXT,
                    bio              TEXT,
                    preferred_meetup TEXT,
                    active           INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
                    created_at       TEXT    NOT NULL,
                    average_rating   REAL    NOT NULL DEFAULT 0
                                             CHECK (average_rating >= 0 AND average_rating <= 5),
                    rating_count     INTEGER NOT NULL DEFAULT 0 CHECK (rating_count >= 0)
                )
                """);
    }

    /* 9.3.2 Listings. seller_id ties a listing to the account that owns it while that account
     * exists; seller_username and seller_full_name are the text a screen still shows afterwards, so
     * that a deleted account leaves readable records behind (BR-27). The two reason columns stay
     * apart: a rejection is why a submission never went live, a removal is why a live listing is
     * gone, and approving a rejection does not clear it.
     *
     * The "price is required for SELL" and "lending days are required for LEND" rules are checked by
     * ListingValidator (2.1.1), not here: they have to come back as field-level messages on a form,
     * and writing them twice invites the two copies to disagree. Only values that are wrong in any
     * case are fenced here. */
    private void createListings(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS listings (
                    id               TEXT    PRIMARY KEY,
                    title            TEXT    NOT NULL,
                    description      TEXT,
                    category         TEXT    NOT NULL,
                    type             TEXT    NOT NULL CHECK (type IN ('SELL', 'LEND', 'GIVEAWAY')),
                    status           TEXT    NOT NULL CHECK (status IN ('PENDING_REVIEW', 'LIVE',
                                                    'REJECTED', 'RESERVED', 'SOLD', 'LENT', 'GIVEN',
                                                    'REMOVED')),
                    item_condition   TEXT,
                    price            REAL             CHECK (price IS NULL OR price >= 0),
                    lending_days     INTEGER          CHECK (lending_days IS NULL OR lending_days > 0),
                    meetup_location  TEXT,
                    seller_id        TEXT    NOT NULL,
                    seller_username  TEXT    NOT NULL,
                    seller_full_name TEXT,
                    posted_at        TEXT    NOT NULL,
                    reviewed_at      TEXT,
                    reviewed_by      TEXT,
                    rejection_reason TEXT,
                    removed_reason   TEXT,
                    removed_at       TEXT,
                    removed_by       TEXT,
                    created_by_admin INTEGER NOT NULL DEFAULT 0 CHECK (created_by_admin IN (0, 1)),
                    created_by       TEXT,
                    view_count       INTEGER NOT NULL DEFAULT 0 CHECK (view_count >= 0)
                )
                """);
    }

    /* 9.3.3 Photos of a listing, one row each, ordered by position. The key is the listing plus the
     * position because a photo has no identity of its own: it is the nth picture of one listing.
     * This is the only foreign key in the schema: a photo is not a record of its own and must go
     * when its listing is deleted for good (3.7.8). The upper bound of six photos (2.1.1) is
     * enforced here as well as in the validator, since nothing else would stop a seventh row. */
    private void createListingPhotos(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS listing_photos (
                    listing_id TEXT    NOT NULL REFERENCES listings(id) ON DELETE CASCADE,
                    position   INTEGER NOT NULL CHECK (position BETWEEN 0 AND 5),
                    path       TEXT    NOT NULL,
                    PRIMARY KEY (listing_id, position)
                )
                """);
    }

    /* 9.3.4 Deals. No foreign key to users or listings (9.3.8): BR-27 keeps the trading record after
     * the account is gone, and a permanent listing deletion is refused while a deal exists (BR-24),
     * so a cascade would only ever delete history. buyer_id / seller_id tie a deal to the accounts
     * that traded while they exist; the usernames beside them are what the screens still print.
     *
     * status holds DealStatus names. The in-memory store wrote "Accepted" for a settled deal; 1.1.10
     * maps that to COMPLETED, so the seed data of 9.7 changes the value rather than the column. */
    private void createDeals(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS deals (
                    id              TEXT    PRIMARY KEY,
                    listing_id      TEXT    NOT NULL,
                    listing_title   TEXT,
                    buyer_id        TEXT,
                    buyer_username  TEXT    NOT NULL,
                    seller_id       TEXT,
                    seller_username TEXT    NOT NULL,
                    deal_type       TEXT             CHECK (deal_type IN ('SELL', 'LEND', 'GIVEAWAY')),
                    status          TEXT    NOT NULL CHECK (status IN ('IN_PROGRESS', 'COMPLETED',
                                                     'RETURNED', 'CANCELLED')),
                    offer_price     REAL             CHECK (offer_price IS NULL OR offer_price >= 0),
                    borrow_start    TEXT,
                    borrow_end      TEXT,
                    created_at      TEXT    NOT NULL,
                    completed_at    TEXT,
                    rated           INTEGER NOT NULL DEFAULT 0 CHECK (rated IN (0, 1))
                )
                """);
    }

    /* Offers: one buyer's request on one listing, whether a price offer, a borrow request or a claim
     * on a giveaway. The lifecycle is the same for the three, so the three share one table and the
     * kind column says which value the price and began_borrow_date carry.
     *
     * The table is not in the 9.3 list, but three flows read it: BR-23 turns every open offer into
     * DECLINED when a listing is taken down, 3.3.9 refuses a permanent account deletion while an
     * open offer exists, and 3.7.4 lists the offers of one listing. seller_id / seller_username are
     * copied in so that a takedown can reach the affected buyers and so that the row still reads
     * after the listing or the account is gone. No foreign key, for the same reason as deals (9.3.8). */
    private void createOffers(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS offers (
                    id                 TEXT    PRIMARY KEY,
                    listing_id         TEXT    NOT NULL,
                    listing_title      TEXT,
                    buyer_id           TEXT,
                    buyer_username     TEXT    NOT NULL,
                    seller_id          TEXT,
                    seller_username    TEXT    NOT NULL,
                    kind               TEXT             CHECK (kind IN ('SELL', 'LEND', 'GIVEAWAY')),
                    price              REAL             CHECK (price IS NULL OR price >= 0),
                    began_borrow_date  TEXT,
                    created_at         TEXT    NOT NULL,
                    status             TEXT    NOT NULL CHECK (status IN ('PENDING', 'COUNTERED',
                                                     'ACCEPTED', 'DECLINED', 'WITHDRAWN'))
                )
                """);
    }

    /* 9.3.5 Reviews, hidden ones included: BR-28 keeps a hidden review in the record with the reason
     * and the administrator who hid it, and only keeps it off the seller's page.
     *
     * deal_id is what 3.8.3 shows as "the deal this review belongs to"; it is nullable because the
     * seeded review predates any deal and a review is possible without one. rating is fenced because
     * 1-5 is a closed range rather than a business branch, so there is no message to phrase for it. */
    private void createReviews(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS reviews (
                    id              TEXT    PRIMARY KEY,
                    deal_id         TEXT,
                    listing_title   TEXT,
                    seller_id       TEXT,
                    seller_username TEXT    NOT NULL,
                    buyer_id        TEXT,
                    buyer_username  TEXT    NOT NULL,
                    rating          INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5),
                    comment         TEXT,
                    seller_reply    TEXT,
                    hidden          INTEGER NOT NULL DEFAULT 0 CHECK (hidden IN (0, 1)),
                    hidden_reason   TEXT,
                    hidden_at       TEXT,
                    hidden_by       TEXT,
                    created_at      TEXT    NOT NULL
                )
                """);
    }

    /* 9.3.6 Notifications. category is the shared ten-value vocabulary of 1.1.8, fenced here so that
     * a category no filter matches cannot be stored. target_type / target_id carry the record a
     * notification jumps to (1.2.20); they are two text columns rather than a table because the
     * targets are unrelated records (a listing, an account, a report) and 3.6.5 already treats a
     * missing target as normal. */
    private void createNotifications(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS notifications (
                    id          TEXT    PRIMARY KEY,
                    username    TEXT    NOT NULL,
                    title       TEXT,
                    message     TEXT,
                    category    TEXT    NOT NULL CHECK (category IN ('OFFER', 'CHAT', 'REMINDER',
                                                    'LISTING', 'RATING', 'ACCOUNT', 'SYSTEM',
                                                    'SUBMISSION', 'MODERATION', 'DEAL')),
                    timestamp   TEXT    NOT NULL,
                    is_read     INTEGER NOT NULL DEFAULT 0 CHECK (is_read IN (0, 1)),
                    target_type TEXT,
                    target_id   TEXT
                )
                """);
    }

    /* 9.3.7 Reports of a listing. Three states only (1.1.7 / BR-29): dismissing leaves the listing
     * alone, taking it down marks every open report on it as actioned, and there is no state in
     * between, which keeps "open reports" countable for the badge of 3.9.8.
     *
     * listing_title and seller_username are copied in for the same reason as elsewhere: the queue of
     * 3.9.2 still has to show what the report was about after the listing is gone.
     *
     * buyer_id is NOT NULL because it is the key BR-13 counts on: the partial unique index below
     * compares it, and SQLite treats every NULL as distinct, so a nullable column would let the same
     * buyer open two reports by leaving it unset. A report always comes from a signed-in buyer, so
     * there is no case that needs it empty. */
    private void createListingReports(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS listing_reports (
                    id              TEXT    PRIMARY KEY,
                    listing_id      TEXT    NOT NULL,
                    listing_title   TEXT,
                    seller_id       TEXT,
                    seller_username TEXT    NOT NULL,
                    buyer_id        TEXT    NOT NULL,
                    buyer_username  TEXT    NOT NULL,
                    reason          TEXT    NOT NULL,
                    status          TEXT    NOT NULL CHECK (status IN ('OPEN', 'DISMISSED', 'ACTIONED')),
                    created_at      TEXT    NOT NULL,
                    handled_at      TEXT,
                    handled_by      TEXT
                )
                """);
    }

    /* Audit trail of administrative actions that leave no trace on the record they act on. A
     * permanent account deletion removes the account row itself, so the account can no longer say
     * who removed it or when (3.3.8 / BR-27); the entry written beforehand is what remains.
     *
     * Append only: nothing in the application updates or removes an entry, so the sequence of rows is
     * the history of who did what. target holds an identifier of a record that may no longer exist,
     * which is why there is no foreign key here and why target is text rather than a pair of columns
     * pointing at one table. Like offers, this table is not in the 9.3 list; without it the audit
     * entries the admin flows already write would be lost with the in-memory store. */
    private void createAuditEntries(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS audit_entries (
                    id             TEXT PRIMARY KEY,
                    action         TEXT NOT NULL,
                    target         TEXT NOT NULL,
                    actor_username TEXT NOT NULL,
                    detail         TEXT,
                    timestamp      TEXT NOT NULL
                )
                """);
    }

    /* 9.12 The status a deal passed through, one row per change (3.5.5). The deal row can only say
     * what its status is now; the record of 3.5 has to print every state the trade went through and
     * when each began, and nothing else in the schema records that.
     *
     * Append only, like audit_entries: a transition is a fact about the past, so nothing in the
     * application rewrites or removes one. There is no unique key on (deal_id, status) either,
     * because a deal may return to a state it already held and both rows are then part of the life
     * of the trade.
     *
     * No foreign key to deals, for the reason of 9.3.8: the trading record outlives the accounts that
     * traded, and a cascade would delete exactly the history this table exists to keep.
     * actor_username is nullable because the seeded trades were struck before anyone signed in. */
    private void createDealStatusHistory(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS deal_status_history (
                    id             TEXT    PRIMARY KEY,
                    deal_id        TEXT    NOT NULL,
                    status         TEXT    NOT NULL CHECK (status IN ('IN_PROGRESS', 'COMPLETED',
                                                     'RETURNED', 'CANCELLED')),
                    changed_at     TEXT    NOT NULL,
                    actor_username TEXT
                )
                """);
        execute(connection,
                "CREATE INDEX IF NOT EXISTS deal_history_by_deal"
                        + " ON deal_status_history(deal_id, changed_at)");
    }

    /* 9.3.9 Indexes. One per lookup that a screen actually makes; the *_username columns are left
     * out on purpose, because they are only ever selected for display and never filtered on (every
     * relation is by id, 9.4.8).
     *
     * The partial unique index is BR-13: one buyer may have at most one open report per listing. The
     * service checks first so that the user gets a sentence instead of a constraint error, and this
     * index is what holds when the same buyer submits twice at once. SQLite skips partial indexes in
     * the planner only when the WHERE clause does not imply theirs, so 'OPEN' queries still use it. */
    private void createIndexes(Connection connection) throws SQLException {
        execute(connection, "CREATE INDEX IF NOT EXISTS listings_seller ON listings(seller_id)");
        execute(connection, "CREATE INDEX IF NOT EXISTS listings_status ON listings(status)");
        execute(connection, "CREATE INDEX IF NOT EXISTS deals_listing ON deals(listing_id)");
        execute(connection, "CREATE INDEX IF NOT EXISTS deals_buyer ON deals(buyer_id)");
        execute(connection, "CREATE INDEX IF NOT EXISTS deals_seller ON deals(seller_id)");
        execute(connection, "CREATE INDEX IF NOT EXISTS offers_listing ON offers(listing_id)");
        execute(connection, "CREATE INDEX IF NOT EXISTS offers_buyer ON offers(buyer_id)");
        execute(connection, "CREATE INDEX IF NOT EXISTS offers_seller ON offers(seller_id)");
        execute(connection, "CREATE INDEX IF NOT EXISTS reviews_seller ON reviews(seller_id)");
        execute(connection, "CREATE INDEX IF NOT EXISTS reviews_buyer ON reviews(buyer_id)");
        execute(connection,
                "CREATE INDEX IF NOT EXISTS notifications_recipient"
                        + " ON notifications(username, timestamp)");
        execute(connection,
                "CREATE INDEX IF NOT EXISTS reports_listing ON listing_reports(listing_id)");
        execute(connection,
                "CREATE INDEX IF NOT EXISTS reports_status ON listing_reports(status)");
        execute(connection,
                "CREATE INDEX IF NOT EXISTS audit_by_time ON audit_entries(timestamp)");
        execute(connection, """
                CREATE UNIQUE INDEX IF NOT EXISTS reports_one_open_per_buyer
                    ON listing_reports(listing_id, buyer_id) WHERE status = 'OPEN'
                """);
    }

    private void execute(Connection connection, String ddl) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(ddl);
        }
    }

    /* PRAGMA does not take bound parameters, so the number is concatenated. It is an int taken from
     * a constant of this class, never from a caller, so there is nothing to escape. */
    private void writeVersion(Connection connection, int version) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA user_version = " + version);
        }
    }
}
