package com.hkust.marketplace.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

/**
 * One open SQLite database: a JDBC URL, one connection, and the transaction that may be running on
 * that connection.
 *
 * <p>There is deliberately no static singleton (9.2.1). The application builds one instance at
 * start-up and hands it to every repository (9.5.1 / 9.6.2); a test builds its own, usually against
 * an in-memory database via {@link #openUrl(String)}, so two test classes never share state.
 *
 * <p>One connection rather than a pool: the programme is a single-user desktop application, and
 * SQLite serialises writes anyway. One connection also makes "the transaction" unambiguous — a
 * repository asks {@link #currentConnection()} and receives the transactional connection whenever
 * {@link #inTransaction(TransactionWork)} is running, and the main connection otherwise.
 *
 * <p>Typical use:
 * <pre>{@code
 * Database database = Database.open("app/data/marketplace.db");
 * new SchemaInitializer(database).migrate();
 * database.inTransaction(connection -> { ... writes on one or more tables ... });
 * database.close();
 * }</pre>
 *
 * @see SchemaInitializer for the DDL and the schema version
 * @see IdSequence for identifier allocation
 */
public final class Database implements AutoCloseable {

    private final String url;
    private final Connection connection;

    /** Non-null only between the begin and the commit of {@link #inTransaction(TransactionWork)}. */
    private Connection transactionConnection;

    private Database(String url, Connection connection) {
        this.url = url;
        this.connection = connection;
    }

    /**
     * Opens (and creates, if absent) a database file.
     *
     * <p>Missing parent directories are created first: the data directory is not tracked by git
     * (9.1.3), so on a fresh clone it does not exist and SQLite would refuse to create the file
     * inside it.
     *
     * @param path the database file, relative to the working directory or absolute
     * @return an open database; the caller owns it and must call {@link #close()}
     * @throws DataAccessException if the directory cannot be created or the file cannot be opened
     */
    public static Database open(String path) {
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("A database path is required.");
        }
        Path file = Paths.get(path).toAbsolutePath();
        Path directory = file.getParent();
        if (directory != null) {
            try {
                Files.createDirectories(directory);
            } catch (IOException e) {
                throw new DataAccessException("Could not create the database directory: " + e.getMessage(), e);
            }
        }
        return openUrl("jdbc:sqlite:" + file);
    }

    /**
     * Opens a database from a complete JDBC URL.
     *
     * <p>This is the entry point for tests: {@code jdbc:sqlite:file:test?mode=memory&cache=shared}
     * gives an in-memory database that is discarded when the last connection closes.
     *
     * @param jdbcUrl a {@code jdbc:sqlite:} URL
     * @return an open database; the caller owns it and must call {@link #close()}
     * @throws DataAccessException if the connection cannot be opened
     */
    public static Database openUrl(String jdbcUrl) {
        Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        try {
            Connection connection = DriverManager.getConnection(jdbcUrl);
            Database database = new Database(jdbcUrl, connection);
            database.applyPragmas();
            return database;
        } catch (SQLException e) {
            throw DataAccessException.wrap("Could not open the database", e);
        }
    }

    /* 9.2.1 Both pragmas are per connection, so they are set once here and last as long as the
     * connection does. foreign_keys is OFF by default in SQLite and has to be switched on or the
     * REFERENCES clauses in the DDL do nothing. journal_mode WAL survives in the file, but it is
     * still set here so that an existing database is upgraded too; an in-memory database answers
     * "memory" and keeps its own journal, which is not an error. */
    private void applyPragmas() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA journal_mode = WAL");
        }
    }

    /**
     * The connection to use when no transaction is in progress.
     *
     * <p>Repository implementations should prefer {@link #currentConnection()}, which returns this
     * connection only when there is nothing else to return.
     *
     * @return the connection this database was opened with
     */
    public Connection connection() {
        return connection;
    }

    /**
     * The connection a statement must run on right now.
     *
     * <p>Inside {@link #inTransaction(TransactionWork)} this is the connection carrying that
     * transaction; outside one it is the database's own connection. Repositories always use this,
     * so the same repository method runs in the caller's transaction when there is one.
     *
     * @return the transactional connection if a transaction is running, otherwise the main one
     */
    public Connection currentConnection() {
        return transactionConnection != null ? transactionConnection : connection;
    }

    /**
     * Runs {@code work} as one transaction: begin, work, commit; on any failure roll back and let the
     * failure out.
     *
     * <p>Called while a transaction is already running, the work joins that transaction instead of
     * opening a second one — a nested call therefore commits or rolls back with its caller, and a
     * failure inside it rolls back the whole thing. This is what lets a service call another
     * service's write method without either of them knowing whether it is the outermost one (9.5.9).
     *
     * <p>A {@link SQLException} comes out as a {@link DataAccessException}. Any other runtime
     * exception is rethrown unchanged: it carries its own meaning (a validation failure raised by a
     * service, for instance), and calling that a data access failure would mislabel it.
     *
     * @param work the statements to run on the connection handed to it
     * @throws DataAccessException if the transaction could not be started, failed, or committed
     */
    public void inTransaction(TransactionWork work) {
        Objects.requireNonNull(work, "work");

        if (transactionConnection != null) {
            runWithin(transactionConnection, work);
            return;
        }

        try {
            connection.setAutoCommit(false);
        } catch (SQLException e) {
            throw DataAccessException.wrap("Could not begin a database transaction", e);
        }

        transactionConnection = connection;
        try {
            work.run(connection);
            connection.commit();
        } catch (SQLException e) {
            rollbackQuietly();
            throw DataAccessException.wrap("The database transaction failed", e);
        } catch (RuntimeException e) {
            rollbackQuietly();
            throw e;
        } finally {
            transactionConnection = null;
            restoreAutoCommit();
        }
    }

    private void runWithin(Connection active, TransactionWork work) {
        try {
            work.run(active);
        } catch (SQLException e) {
            throw DataAccessException.wrap("The database transaction failed", e);
        }
    }

    /* The rollback runs because something else already went wrong; the reason worth reporting is
     * the original failure, so a failing rollback does not replace it. */
    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // See the comment above: the original exception is the one that is propagated.
        }
    }

    /* A connection that cannot leave transaction mode is unusable, and the next statement on it
     * fails with a message of its own. Throwing here would replace the exception already on its
     * way out of inTransaction. */
    private void restoreAutoCommit() {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException ignored) {
            // See the comment above.
        }
    }

    /**
     * Closes the connection. Further use of this database fails.
     *
     * @throws DataAccessException if the connection cannot be closed
     */
    @Override
    public void close() {
        try {
            if (!connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            throw DataAccessException.wrap("Could not close the database", e);
        }
    }

    /** The URL this database was opened with, for log lines and test failure messages. */
    @Override
    public String toString() {
        return "Database[" + url + "]";
    }

    /**
     * The work of one transaction.
     *
     * <p>Declared as a functional interface so that a transaction reads as a lambda, and with
     * {@code throws SQLException} so that repository code does not have to convert driver
     * exceptions at every statement — {@link Database#inTransaction(TransactionWork)} converts once,
     * at the boundary.
     */
    @FunctionalInterface
    public interface TransactionWork {
        /**
         * Runs the statements of one transaction.
         *
         * @param connection the connection the transaction runs on; never null, never the caller's
         *                   to close
         * @throws SQLException if a statement fails; the transaction is rolled back
         */
        void run(Connection connection) throws SQLException;
    }
}
