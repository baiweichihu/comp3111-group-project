package com.hkust.marketplace;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.db.SchemaInitializer;
import com.hkust.marketplace.services.PhotoStore;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * An empty database in memory, for tests (9.9.1).
 *
 * <p>Each call returns a database of its own, so two test classes never share state. The URL is the
 * one SQLite needs for an in-memory database shared by connections: {@code mode=memory} gives the
 * database a name of its own, and {@code cache=shared} keeps it alive as long as the connection the
 * returned {@link Database} holds is open.
 *
 * <p>The schema is created before the database is handed out, because every test starts from tables
 * rather than from migration steps of its own.
 *
 * <p>Callers close the database; a test class does that in {@code @AfterEach}.
 */
public final class TestDatabase {

    private TestDatabase() {
        // Utility class: no instances.
    }

    /**
     * Opens an in-memory database with the current schema and no rows.
     *
     * @return an open database owned by the caller
     */
    public static Database open() {
        Database database = Database.openUrl(
                "jdbc:sqlite:file:" + UUID.randomUUID() + "?mode=memory&cache=shared");
        new SchemaInitializer(database).migrate();
        try {
            redirectPhotos(Files.createTempDirectory("marketplace-test-photos"));
        } catch (IOException failed) {
            throw new UncheckedIOException("Could not make a photo directory for the test", failed);
        }
        return database;
    }

    /**
     * Points the photo store at a directory the test owns.
     *
     * <p>The seed copies a sample picture onto every listing (9.11.12), so a test that seeds would
     * otherwise write into the photo directory a real run uses. A test that seeds without opening a
     * database through {@link #open()} calls this itself.
     *
     * @param root directory to receive the copies
     */
    public static void redirectPhotos(Path root) {
        System.setProperty(PhotoStore.ROOT_PROPERTY, root.toString());
    }
}
