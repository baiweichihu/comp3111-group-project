package com.hkust.marketplace;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.db.SchemaInitializer;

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
        return database;
    }
}
