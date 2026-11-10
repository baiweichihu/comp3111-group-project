package com.hkust.marketplace;

import com.hkust.marketplace.db.DataAccessException;
import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.db.IdSequence;
import com.hkust.marketplace.db.SchemaInitializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Tests for the database infrastructure (Task 9.2, TODO 9.2.1 to 9.2.5).
//
// What these tests pin down:
//   - the pragmas really apply to the connection, because foreign_keys is off by default and the
//     REFERENCES clauses would silently do nothing without it;
//   - a transaction commits its writes, and rolls them back both when a statement fails and when
//     the work raises a business failure;
//   - a nested inTransaction joins the outer one instead of committing on its own, which is what
//     lets a service call another service's write method (9.5.9);
//   - identifiers keep the prefixes and starting numbers the screenshots and demo data have
//     (9.2.5), and a number taken inside a failed transaction is released again;
//   - migrate() is idempotent, and refuses a file written by a newer build;
//   - the constraints of the tables really refuse bad rows (9.3.1 to 9.3.7 plus offers): a duplicate
//     username, a role, deal status, offer status, kind or notification category outside its
//     enumeration, the old "Accepted" deal spelling, a negative price, a rating outside one to five,
//     a seventh photo, a photo outliving its listing, and a second open report from the same buyer
//     (BR-13);
//   - an audit entry outlives the record it names, which is the whole point of the table (BR-27);
//   - a deal transition carries one of the four DealStatus names and may name no actor (9.12), and
//     a file left at the previous schema version gains the tables of the later steps.
//
// Fixtures: every test opens its own in-memory database, so no test shares state with another. The
// one test that needs a file uses @TempDir, which JUnit deletes afterwards. The notes table is a
// throwaway for the transaction tests; the users, listings and listing_photos tests use the real
// tables from 9.3.1 to 9.3.3.
//
// Running:
//   cd app
//   .\mvnw.cmd test
@DisplayName("Database - connection, transactions and identifier allocation")
class DatabaseTest {

    private Database database;

    @AfterEach
    void closeDatabase() {
        if (database != null) {
            database.close();
            database = null;
        }
    }

    // --- opening -------------------------------------------------------------------------------

    @Test
    @DisplayName("Opening a file database creates its directory, and its pragmas take effect")
    void open_createsTheFileAndAppliesPragmas(@TempDir Path tempDir) throws Exception {
        // Input: a path two levels below the temporary directory, so the directory is missing too.
        Path file = tempDir.resolve("data").resolve("marketplace.db");

        // Action
        database = Database.open(file.toString());

        // Expected: 9.1.3 keeps the data directory out of git, so a fresh clone has none and
        // SQLite cannot create a file inside a directory that does not exist.
        assertTrue(Files.exists(file), "the database file is created");
        assertEquals(1, pragma("foreign_keys"), "REFERENCES clauses are enforced");
        assertEquals("wal", pragmaText("journal_mode"), "the write-ahead log is on");
    }

    // --- transactions --------------------------------------------------------------------------

    @Test
    @DisplayName("A transaction that finishes commits its writes")
    void inTransaction_commits() throws Exception {
        // Input
        Database db = memory();
        db.inTransaction(DatabaseTest::createNotes);

        // Action
        db.inTransaction(connection -> insertNote(connection, "kept"));

        // Expected
        assertEquals(List.of("kept"), notes(db));
    }

    @Test
    @DisplayName("A failed statement rolls the whole transaction back and is reported as a data failure")
    void inTransaction_rollsBackOnSqlFailure() throws Exception {
        // Input
        Database db = memory();
        db.inTransaction(DatabaseTest::createNotes);

        // Action
        DataAccessException failure = assertThrows(DataAccessException.class, () ->
                db.inTransaction(connection -> {
                    insertNote(connection, "doomed");
                    throw new SQLException("boom");
                }));

        // Expected: the driver's own wording survives, because the controller prints it (9.2.4).
        assertTrue(failure.getMessage().contains("boom"), "the driver message is kept");
        assertTrue(notes(db).isEmpty(), "the write before the failure is gone");
    }

    @Test
    @DisplayName("A business failure rolls back too, and comes out changed")
    void inTransaction_rollsBackAndRethrowsRuntimeFailures() throws Exception {
        // Input
        Database db = memory();
        db.inTransaction(DatabaseTest::createNotes);

        // Action
        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class, () ->
                db.inTransaction(connection -> {
                    insertNote(connection, "doomed");
                    throw new IllegalArgumentException("rejected by a rule");
                }));

        // Expected: a validation failure keeps its own type; wrapping it as a data access failure
        // would mislabel it.
        assertEquals("rejected by a rule", failure.getMessage());
        assertTrue(notes(db).isEmpty(), "the write before the failure is gone");
    }

    @Test
    @DisplayName("A nested transaction joins the outer one instead of committing on its own")
    void inTransaction_joinsTheRunningTransaction() throws Exception {
        // Input
        Database db = memory();
        db.inTransaction(DatabaseTest::createNotes);

        // Action
        assertThrows(IllegalStateException.class, () ->
                db.inTransaction(outer -> {
                    insertNote(outer, "outer");
                    db.inTransaction(inner -> {
                        assertSame(outer, db.currentConnection(), "the inner call runs on the outer connection");
                        insertNote(inner, "inner");
                    });
                    throw new IllegalStateException("the outer work fails afterwards");
                }));

        // Expected: nothing was committed by the inner call, so both writes are gone.
        assertTrue(notes(db).isEmpty(), "the joined write is rolled back with the outer transaction");
    }

    // --- identifier sequences ------------------------------------------------------------------

    @Test
    @DisplayName("Identifiers keep the prefixes and starting numbers of the in-memory store")
    void nextId_startsWhereTheInMemoryStoreStarted() throws Exception {
        // Input
        IdSequence ids = new IdSequence(memory());

        // Action + Expected
        assertEquals("L101", ids.nextId("listing"));
        assertEquals("L102", ids.nextId("listing"), "the second listing continues the sequence");
        assertEquals("D501", ids.nextId("deal"));
        assertEquals("N1", ids.nextId("notification"));
        assertEquals("R1", ids.nextId("review"));
        assertEquals("O1", ids.nextId("offer"));
        assertEquals("U1", ids.nextId("user"));
        assertEquals("RP1", ids.nextId("report"));
        assertEquals("AU1", ids.nextId("audit"));
    }

    @Test
    @DisplayName("A number allocated inside a failed transaction is released again")
    void nextId_followsTheEnclosingTransaction() throws Exception {
        // Input
        IdSequence ids = new IdSequence(memory());
        assertEquals("L101", ids.nextId("listing"));

        // Action
        assertThrows(IllegalStateException.class, () -> database.inTransaction(connection -> {
            assertEquals("L102", ids.nextId("listing"));
            throw new IllegalStateException("the work fails after taking a number");
        }));

        // Expected: no gap, so a takedown that is rolled back does not consume identifiers.
        assertEquals("L102", ids.nextId("listing"), "the released number is handed out again");
    }

    @Test
    @DisplayName("An unknown sequence name is rejected as a programming error")
    void nextId_rejectsUnknownSequences() throws Exception {
        // Input
        IdSequence ids = new IdSequence(memory());

        // Action
        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> ids.nextId("invoices"));

        // Expected
        assertTrue(failure.getMessage().contains("invoices"), "the message names the offending sequence");
    }

    // --- schema version ------------------------------------------------------------------------

    @Test
    @DisplayName("A file left at the previous version gains the tables of the later steps")
    void migrate_upgradesAnOlderFile(@TempDir Path tempDir) throws Exception {
        // Input: a file migrated by this build, then rewound to the version of the first release and
        // stripped of the table the second step adds - which is the state of a database created
        // before 9.12 as far as the header is concerned.
        Path file = tempDir.resolve("marketplace.db");
        database = Database.open(file.toString());
        new SchemaInitializer(database).migrate();
        database.inTransaction(connection -> {
            execute(connection, "DROP TABLE deal_status_history");
            execute(connection, "PRAGMA user_version = 1");
        });

        // Action
        new SchemaInitializer(database).migrate();

        // Expected: step 2 ran again and put its table back; step 1 was skipped, because its version
        // was still recorded and re-running it is not what a newer file needs.
        assertEquals(SchemaInitializer.SCHEMA_VERSION, new SchemaInitializer(database).version());
        assertEquals(0, count(database, "deal_status_history"));
    }

    // --- tables --------------------------------------------------------------------------------

    @Test
    @DisplayName("A username cannot be used twice, and a role outside the three is refused")
    void users_rejectDuplicateUsernamesAndUnknownRoles() throws Exception {
        // Input
        Database db = memory();
        db.inTransaction(connection -> insertUser(connection, "U1", "alice", "BUYER"));

        // Action + Expected: BR-2 uniqueness, and closed vocabularies so that a typo cannot land.
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertUser(connection, "U2", "alice", "BUYER")),
                "username is unique across roles");
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertUser(connection, "U3", "bob", "GUEST")),
                "only the three UserRole values are accepted");
        assertEquals(1, count(db, "users"), "the two refused inserts left nothing behind");
    }

    @Test
    @DisplayName("A listing status outside the eight values and a negative price are both refused")
    void listings_rejectUnknownStatusesAndNegativePrices() throws Exception {
        // Input
        Database db = memory();
        db.inTransaction(connection -> insertListing(connection, "L101", "LIVE", 10.0));

        // Action + Expected
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertListing(connection, "L102", "ON_HOLD", 10.0)),
                "only the eight ListingStatus names are accepted");
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertListing(connection, "L103", "LIVE", -1.0)),
                "a price is never negative");
        assertEquals(1, count(db, "listings"), "the two refused inserts left nothing behind");
    }

    @Test
    @DisplayName("Photos are bounded at six and disappear with their listing")
    void listingPhotos_areBoundedAndCascade() throws Exception {
        // Input: a listing with the full six photos (2.1.1).
        Database db = memory();
        db.inTransaction(connection -> {
            insertListing(connection, "L101", "LIVE", 10.0);
            for (int position = 0; position < 6; position++) {
                insertPhoto(connection, "L101", position);
            }
        });

        // Action + Expected
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertPhoto(connection, "L101", 6)),
                "a seventh photo has no position to occupy");

        db.inTransaction(connection -> execute(connection, "DELETE FROM listings WHERE id = 'L101'"));
        assertEquals(0, count(db, "listing_photos"), "the only foreign key cascades (9.3.3)");
    }

    @Test
    @DisplayName("A deal status outside DealStatus is refused, including the old Accepted spelling")
    void deals_rejectUnknownStatuses() throws Exception {
        // Input
        Database db = memory();

        // Action + Expected: 6.1 maps the in-memory "Accepted" onto COMPLETED during seeding (9.7),
        // so the old spelling must not be storable any more.
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertDeal(connection, "D501", "Accepted")),
                "the settled state is spelled COMPLETED from 1.1.10 on");
        db.inTransaction(connection -> insertDeal(connection, "D502", "COMPLETED"));
        assertEquals(1, count(db, "deals"));
    }

    @Test
    @DisplayName("A reviewed state outside DealStatus is refused, and a transition may name no actor")
    void dealStatusHistory_spellsTheSameFourStates() throws Exception {
        // Input
        Database db = memory();

        // Action + Expected: 9.12 keeps the same four names as deals.status, so the life of a trade
        // cannot contain a state the rest of the programme has no wording for. The old "Accepted"
        // spelling fails here too, for the reason 1.1.10 gives.
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertHistory(connection, "DH1", "Accepted", null)),
                "a transition is stored by DealStatus name");
        db.inTransaction(connection -> insertHistory(connection, "DH2", "COMPLETED", "admin"));

        // Expected: a step no account performed leaves the actor empty, which is the normal case for
        // the seeded trades and for a deal cancelled by a takedown of its listing (BR-23).
        db.inTransaction(connection -> insertHistory(connection, "DH3", "IN_PROGRESS", null));
        assertEquals(2, count(db, "deal_status_history"));
    }

    @Test
    @DisplayName("A review rating must be between one and five")
    void reviews_boundTheRating() throws Exception {
        // Input
        Database db = memory();

        // Action + Expected
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertReview(connection, "R1", 0)));
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertReview(connection, "R2", 6)));
        db.inTransaction(connection -> insertReview(connection, "R3", 5));
        assertEquals(1, count(db, "reviews"));
    }

    @Test
    @DisplayName("A notification category outside the ten values is refused")
    void notifications_useTheClosedCategoryVocabulary() throws Exception {
        // Input
        Database db = memory();

        // Action + Expected: 1.1.8 gives the three parts one vocabulary; a typo must not create a
        // category that no filter of 3.6.1 matches.
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertNotification(connection, "N1", "PROMO")));
        db.inTransaction(connection -> insertNotification(connection, "N2", "MODERATION"));
        assertEquals(1, count(db, "notifications"));
    }

    @Test
    @DisplayName("One buyer may hold only one open report per listing (BR-13)")
    void listingReports_allowOneOpenReportPerBuyer() throws Exception {
        // Input
        Database db = memory();
        db.inTransaction(connection -> insertReport(connection, "RP1", "alice", "OPEN"));

        // Action + Expected: the second open report is refused while the first is still open ...
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertReport(connection, "RP2", "alice", "OPEN")),
                "BR-13: one open report per buyer per listing");

        // ... and accepted once the first one has been dealt with.
        db.inTransaction(connection ->
                execute(connection, "UPDATE listing_reports SET status = 'DISMISSED' WHERE id = 'RP1'"));
        db.inTransaction(connection -> insertReport(connection, "RP3", "alice", "OPEN"));
        assertEquals(2, count(db, "listing_reports"), "a handled report does not block a new one");
    }

    @Test
    @DisplayName("An offer status outside OfferStatus, and a kind outside ListingType, are refused")
    void offers_rejectUnknownStatusesAndKinds() throws Exception {
        // Input
        Database db = memory();

        // Action + Expected: BR-23 counts the open offers of a listing, so an unknown status would
        // make an offer invisible to the takedown that is supposed to close it.
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertOffer(connection, "O1", "OPEN", "SELL")),
                "the five OfferStatus names are the only ones accepted");
        assertThrows(DataAccessException.class,
                () -> db.inTransaction(connection -> insertOffer(connection, "O2", "PENDING", "RENT")),
                "an offer is on a sale, a lend or a giveaway");
        db.inTransaction(connection -> insertOffer(connection, "O3", "PENDING", "SELL"));
        assertEquals(1, count(db, "offers"));
    }

    @Test
    @DisplayName("An audit entry can name a record that no longer exists")
    void auditEntries_outliveTheirTarget() throws Exception {
        // Input: the target is a username that is not in users, which is the normal case, because the
        // entry is written just before the account it names is deleted (3.3.8 / BR-27).
        Database db = memory();

        // Action
        db.inTransaction(connection -> insertAudit(connection, "AU1", "deleted-user"));

        // Expected: no foreign key, so the trail survives the row it describes.
        assertEquals(1, count(db, "audit_entries"));
    }

    @Test
    @DisplayName("Migrating twice leaves the schema at its current version")
    void migrate_isIdempotent() throws Exception {
        // Input: memory() already migrated once.
        Database db = memory();
        SchemaInitializer schema = new SchemaInitializer(db);
        assertEquals(SchemaInitializer.SCHEMA_VERSION, schema.version());

        // Action
        schema.migrate();

        // Expected
        assertEquals(SchemaInitializer.SCHEMA_VERSION, schema.version(), "a second run changes nothing");
    }

    @Test
    @DisplayName("A file written by a newer build is refused with an explanation")
    void migrate_refusesANewerSchema() {
        // Input
        database = rawMemory();
        database.inTransaction(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA user_version = " + (SchemaInitializer.SCHEMA_VERSION + 1));
            }
        });

        // Action
        DataAccessException failure =
                assertThrows(DataAccessException.class, () -> new SchemaInitializer(database).migrate());

        // Expected
        assertTrue(failure.getMessage().contains("newer"), "the message says why it stops");
    }

    // --- fixtures ------------------------------------------------------------------------------

    private Database rawMemory() {
        database = Database.openUrl("jdbc:sqlite:file:" + UUID.randomUUID() + "?mode=memory&cache=shared");
        return database;
    }

    private Database memory() throws SQLException {
        Database db = rawMemory();
        new SchemaInitializer(db).migrate();
        return db;
    }

    private int pragma(String name) throws SQLException {
        try (Statement statement = database.connection().createStatement();
             ResultSet rows = statement.executeQuery("PRAGMA " + name)) {
            return rows.next() ? rows.getInt(1) : -1;
        }
    }

    private String pragmaText(String name) throws SQLException {
        try (Statement statement = database.connection().createStatement();
             ResultSet rows = statement.executeQuery("PRAGMA " + name)) {
            return rows.next() ? rows.getString(1) : null;
        }
    }

    private static void insertUser(Connection connection, String id, String username, String role)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO users (id, username, full_name, password_hash, role, created_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, id);
            statement.setString(2, username);
            statement.setString(3, "Full Name");
            statement.setString(4, "not-a-real-hash");
            statement.setString(5, role);
            statement.setString(6, "2026-11-04T10:00");
            statement.executeUpdate();
        }
    }

    private static void insertListing(Connection connection, String id, String status, double price)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO listings (id, title, category, type, status, price, seller_id,"
                        + " seller_username, posted_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, id);
            statement.setString(2, "Item " + id);
            statement.setString(3, "Textbooks");
            statement.setString(4, "SELL");
            statement.setString(5, status);
            statement.setDouble(6, price);
            statement.setString(7, "U1");
            statement.setString(8, "alice");
            statement.setString(9, "2026-11-04T10:00");
            statement.executeUpdate();
        }
    }

    private static void insertPhoto(Connection connection, String listingId, int position)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO listing_photos (listing_id, position, path) VALUES (?, ?, ?)")) {
            statement.setString(1, listingId);
            statement.setInt(2, position);
            statement.setString(3, "photo-" + position + ".png");
            statement.executeUpdate();
        }
    }

    private static void insertDeal(Connection connection, String id, String status) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO deals (id, listing_id, buyer_username, seller_username, status, created_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, id);
            statement.setString(2, "L101");
            statement.setString(3, "alice");
            statement.setString(4, "charlie");
            statement.setString(5, status);
            statement.setString(6, "2026-11-04T10:00");
            statement.executeUpdate();
        }
    }

    private static void insertOffer(Connection connection, String id, String status, String kind)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO offers (id, listing_id, buyer_username, seller_username, kind, status,"
                        + " created_at) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, id);
            statement.setString(2, "L101");
            statement.setString(3, "alice");
            statement.setString(4, "charlie");
            statement.setString(5, kind);
            statement.setString(6, status);
            statement.setString(7, "2026-11-04T10:00");
            statement.executeUpdate();
        }
    }

    private static void insertHistory(Connection connection, String id, String status, String actor)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO deal_status_history (id, deal_id, status, changed_at, actor_username)"
                        + " VALUES (?, ?, ?, ?, ?)")) {
            statement.setString(1, id);
            statement.setString(2, "D501");
            statement.setString(3, status);
            statement.setString(4, "2026-11-10T10:00");
            statement.setString(5, actor);
            statement.executeUpdate();
        }
    }

    private static void insertAudit(Connection connection, String id, String target)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO audit_entries (id, action, target, actor_username, timestamp)"
                        + " VALUES (?, ?, ?, ?, ?)")) {
            statement.setString(1, id);
            statement.setString(2, "Account deleted");
            statement.setString(3, target);
            statement.setString(4, "admin");
            statement.setString(5, "2026-11-04T10:00");
            statement.executeUpdate();
        }
    }

    private static void insertReview(Connection connection, String id, int rating) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO reviews (id, seller_username, buyer_username, rating, created_at)"
                        + " VALUES (?, ?, ?, ?, ?)")) {
            statement.setString(1, id);
            statement.setString(2, "charlie");
            statement.setString(3, "alice");
            statement.setInt(4, rating);
            statement.setString(5, "2026-11-04T10:00");
            statement.executeUpdate();
        }
    }

    private static void insertNotification(Connection connection, String id, String category)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO notifications (id, username, title, category, timestamp)"
                        + " VALUES (?, ?, ?, ?, ?)")) {
            statement.setString(1, id);
            statement.setString(2, "admin");
            statement.setString(3, "Title");
            statement.setString(4, category);
            statement.setString(5, "2026-11-04T10:00");
            statement.executeUpdate();
        }
    }

    private static void insertReport(Connection connection, String id, String buyer, String status)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO listing_reports (id, listing_id, seller_username, buyer_id,"
                        + " buyer_username, reason, status, created_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, id);
            statement.setString(2, "L101");
            statement.setString(3, "charlie");
            statement.setString(4, "U-" + buyer);
            statement.setString(5, buyer);
            statement.setString(6, "Listing looks misleading.");
            statement.setString(7, status);
            statement.setString(8, "2026-11-04T10:00");
            statement.executeUpdate();
        }
    }

    private static void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static int count(Database db, String table) throws SQLException {
        try (Statement statement = db.connection().createStatement();
             ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rows.next() ? rows.getInt(1) : -1;
        }
    }

    private static void createNotes(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS notes (body TEXT NOT NULL)");
        }
    }

    private static void insertNote(Connection connection, String body) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("INSERT INTO notes (body) VALUES (?)")) {
            statement.setString(1, body);
            statement.executeUpdate();
        }
    }

    private static List<String> notes(Database db) throws SQLException {
        List<String> bodies = new ArrayList<>();
        try (Statement statement = db.connection().createStatement();
             ResultSet rows = statement.executeQuery("SELECT body FROM notes ORDER BY rowid")) {
            while (rows.next()) {
                bodies.add(rows.getString(1));
            }
        }
        return bodies;
    }
}
