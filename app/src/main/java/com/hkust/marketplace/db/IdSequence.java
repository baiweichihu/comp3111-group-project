package com.hkust.marketplace.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Allocates the next identifier of a named sequence and formats it the way the programme writes
 * identifiers: a letter prefix followed by a number, such as {@code L101}, {@code D501}, {@code N1}.
 *
 * <p>Allocation uses a table rather than SQLite's {@code AUTOINCREMENT}, which is only available for
 * an {@code INTEGER PRIMARY KEY} column; identifiers here are text with a prefix, so SQLite has
 * nothing to count. The table {@code id_sequence} holds one row per sequence, and its
 * {@code next_value} column holds the number that the next call will hand out.
 *
 * <p>Allocation happens inside a transaction. Called while one is running, it joins that
 * transaction, so a number is released if the surrounding write fails — the sequence does not
 * develop gaps when a takedown or a deletion is rolled back. Called on its own, it opens one and
 * commits immediately.
 *
 * <p>The first call of a sequence inserts its row with the starting number of that sequence, which
 * keeps the identifiers the demo data and the screenshots already use: listings start at
 * {@code L101}, deals at {@code D501}. The starting numbers are those of the in-memory store the
 * project used before the database (9.2.5).
 */
public final class IdSequence {

    /* One statement for both the first call and every later one: the row is inserted when it does
     * not exist yet, incremented when it does, and either way the caller gets the number that was
     * handed out. On the insert path the starting number is stored advanced by one, so the returned
     * value is the starting number itself. Requires SQLite 3.35 for RETURNING (and the driver pinned
     * in 9.1.1 carries 3.54), so the older SELECT-then-UPDATE path of 9.2.5 is not needed. */
    private static final String ALLOCATE = """
            INSERT INTO id_sequence (name, next_value) VALUES (?, ?)
                ON CONFLICT(name) DO UPDATE SET next_value = next_value + 1
                RETURNING next_value - 1
            """;

    /* The sequences of the programme, with the prefix and the first number of each. A name that is
     * not in this map is a programming error, not a data error, hence the exception below. */
    private static final Map<String, Format> FORMATS = Map.of(
            "user", new Format("U", 1),
            "listing", new Format("L", 101),
            "deal", new Format("D", 501),
            "offer", new Format("O", 1),
            "review", new Format("R", 1),
            "notification", new Format("N", 1),
            "report", new Format("RP", 1),
            "audit", new Format("AU", 1),
            "history", new Format("DH", 1));

    private final Database database;

    /**
     * @param database the database holding {@code id_sequence}
     */
    public IdSequence(Database database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    /**
     * Allocates the next identifier of one sequence.
     *
     * @param name one of {@code user}, {@code listing}, {@code deal}, {@code offer}, {@code review},
     *             {@code notification}, {@code report}, {@code audit}, {@code history}
     * @return the identifier, prefix included, such as {@code L106}
     * @throws IllegalArgumentException if {@code name} is not a known sequence
     * @throws DataAccessException      if the number cannot be allocated; a failed allocation inside
     *                                  a transaction rolls that transaction back
     */
    public String nextId(String name) {
        Format format = FORMATS.get(name);
        if (format == null) {
            throw new IllegalArgumentException("Unknown identifier sequence: " + name
                    + ". Known sequences: " + FORMATS.keySet() + ".");
        }
        AtomicInteger allocated = new AtomicInteger();
        database.inTransaction(connection -> allocated.set(allocate(connection, name, format.baseline())));
        return format.prefix() + allocated.get();
    }

    private int allocate(Connection connection, String name, int baseline) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(ALLOCATE)) {
            statement.setString(1, name);
            statement.setInt(2, baseline + 1);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new DataAccessException("The identifier sequence '" + name + "' returned no row.");
                }
                return rows.getInt(1);
            }
        }
    }

    /** The prefix and the first number of one sequence. */
    private record Format(String prefix, int baseline) {
    }
}
