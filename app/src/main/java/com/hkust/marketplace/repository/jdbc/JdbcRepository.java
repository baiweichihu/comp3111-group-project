package com.hkust.marketplace.repository.jdbc;

import com.hkust.marketplace.db.DataAccessException;
import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.db.IdSequence;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Groundwork shared by the JDBC repositories: the database handle, the identifier sequences, the
 * conversions between the column types of 9.3.10 / 9.3.11 and the Java types of the model, and the
 * three statements every repository needs.
 *
 * <p>The conversions live here rather than in each repository because they have to be identical
 * everywhere: a timestamp written by one repository and read by another only round-trips while one
 * place writes ISO-8601 text and one place parses it. This is the whole of the "no ORM" decision
 * (9.4.5) — the mapping is written out once, in the open.
 *
 * <p>Statements are prepared on {@link Database#currentConnection()}, so a repository method called
 * inside a transaction of the service layer runs in that transaction without knowing about it
 * (9.2.2).
 */
abstract class JdbcRepository {

    protected final Database database;
    protected final IdSequence ids;

    JdbcRepository(Database database) {
        this.database = Objects.requireNonNull(database, "database");
        this.ids = new IdSequence(database);
    }

    // --- statements ------------------------------------------------------------------------------

    /** Turns one row into an object. */
    @FunctionalInterface
    protected interface RowMapper<T> {
        T map(ResultSet rows) throws SQLException;
    }

    /**
     * Runs a query and maps every row.
     *
     * @param sql    the statement, with {@code ?} for every parameter
     * @param mapper turns one row into an object
     * @param params the values for the placeholders, already in their stored form: text for
     *               timestamps and enumeration names, an int for a boolean
     */
    protected final <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        try (PreparedStatement statement = prepare(sql, params);
             ResultSet rows = statement.executeQuery()) {
            List<T> result = new ArrayList<>();
            while (rows.next()) {
                result.add(mapper.map(rows));
            }
            return result;
        } catch (SQLException e) {
            throw DataAccessException.wrap("Could not read from the database", e);
        }
    }

    /** Runs a query and maps the first row, if there is one. */
    protected final <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... params) {
        try (PreparedStatement statement = prepare(sql, params);
             ResultSet rows = statement.executeQuery()) {
            return rows.next() ? Optional.of(mapper.map(rows)) : Optional.empty();
        } catch (SQLException e) {
            throw DataAccessException.wrap("Could not read from the database", e);
        }
    }

    /** Runs one row count or other single-value query. */
    protected final long count(String sql, Object... params) {
        return queryOne(sql, rows -> rows.getLong(1), params).orElse(0L);
    }

    /**
     * Runs an INSERT, UPDATE or DELETE.
     *
     * @return how many rows it touched
     */
    protected final int update(String sql, Object... params) {
        try (PreparedStatement statement = prepare(sql, params)) {
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw DataAccessException.wrap("Could not write to the database", e);
        }
    }

    private PreparedStatement prepare(String sql, Object[] params) throws SQLException {
        PreparedStatement statement = database.currentConnection().prepareStatement(sql);
        for (int index = 0; index < params.length; index++) {
            statement.setObject(index + 1, params[index]);
        }
        return statement;
    }

    // --- reading ---------------------------------------------------------------------------------

    /** Reads an ISO-8601 text column as a timestamp, or null. */
    protected static LocalDateTime dateTime(ResultSet rows, String column) throws SQLException {
        String raw = rows.getString(column);
        return raw == null ? null : LocalDateTime.parse(raw);
    }

    /** Reads an ISO-8601 text column as a date, or null. */
    protected static LocalDate date(ResultSet rows, String column) throws SQLException {
        String raw = rows.getString(column);
        return raw == null ? null : LocalDate.parse(raw);
    }

    /** Reads a column holding an enumeration constant name, or null when the column is empty. */
    protected static <E extends Enum<E>> E enumValue(Class<E> type, ResultSet rows, String column)
            throws SQLException {
        String raw = rows.getString(column);
        return raw == null ? null : Enum.valueOf(type, raw);
    }

    /** Reads an INTEGER 0/1 column as a boolean. */
    protected static boolean flag(ResultSet rows, String column) throws SQLException {
        return rows.getInt(column) != 0;
    }

    /** Reads a nullable INTEGER column, telling a stored 0 from a NULL. */
    protected static Integer integer(ResultSet rows, String column) throws SQLException {
        int value = rows.getInt(column);
        return rows.wasNull() ? null : value;
    }

    /** Reads a nullable REAL column, telling a stored 0 from a NULL. */
    protected static Double number(ResultSet rows, String column) throws SQLException {
        double value = rows.getDouble(column);
        return rows.wasNull() ? null : value;
    }

    // --- writing ---------------------------------------------------------------------------------

    /** The stored form of a timestamp: ISO-8601 text, or null. */
    protected static String iso(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    /** The stored form of a date: ISO-8601 text, or null. */
    protected static String iso(LocalDate value) {
        return value == null ? null : value.toString();
    }

    /** The stored form of an enumeration: its constant name, or null. */
    protected static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }

    /** The stored form of a boolean: 1 or 0. */
    protected static int flagValue(boolean value) {
        return value ? 1 : 0;
    }

    // --- query fragments -------------------------------------------------------------------------

    /** A LIKE pattern for a case-insensitive "contains" match, or null when there is no keyword. */
    protected static String contains(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return "%" + keyword.trim().toLowerCase() + "%";
    }

    /**
     * Appends {@code WHERE ...} or {@code AND ...} to a clause under construction.
     *
     * <p>The filters of 3.5, 3.7 and 3.8 combine up to seven optional conditions each. Building the
     * clause as the conditions arrive keeps one prepared statement per query instead of a tree of
     * concatenations, and every value still travels as a bound parameter.
     */
    protected static void and(StringBuilder where, String condition) {
        where.append(where.isEmpty() ? " WHERE " : " AND ").append(condition);
    }
}
