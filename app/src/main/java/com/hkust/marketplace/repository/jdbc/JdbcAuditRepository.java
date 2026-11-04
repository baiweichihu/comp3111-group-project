package com.hkust.marketplace.repository.jdbc;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.AuditEntry;
import com.hkust.marketplace.repository.AuditRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * The {@code audit_entries} table.
 *
 * <p>Only two statements are written here, an INSERT and a SELECT, and the absence of the other two
 * is the guarantee: no code path in this build can rewrite an entry, so the rows are the history of
 * what was done rather than the latest opinion about it.
 */
public final class JdbcAuditRepository extends JdbcRepository implements AuditRepository {

    private static final String COLUMNS = "id, action, target, actor_username, detail, timestamp";

    private static final String INSERT = "INSERT INTO audit_entries (" + COLUMNS
            + ") VALUES (?, ?, ?, ?, ?, ?)";

    /**
     * @param database the open database
     */
    public JdbcAuditRepository(Database database) {
        super(database);
    }

    @Override
    public List<AuditEntry> getAllEntries() {
        return query("SELECT " + COLUMNS + " FROM audit_entries ORDER BY timestamp ASC",
                JdbcAuditRepository::map);
    }

    @Override
    public void insert(AuditEntry entry) {
        database.inTransaction(connection -> {
            if (entry.getId() == null) {
                entry.setId(ids.nextId("audit"));
            }
            update(INSERT,
                    entry.getId(), entry.getAction(), entry.getTarget(), entry.getActorUsername(),
                    entry.getDetail(), iso(entry.getTimestamp()));
        });
    }

    private static AuditEntry map(ResultSet rows) throws SQLException {
        AuditEntry entry = new AuditEntry();
        entry.setId(rows.getString("id"));
        entry.setAction(rows.getString("action"));
        entry.setTarget(rows.getString("target"));
        entry.setActorUsername(rows.getString("actor_username"));
        entry.setDetail(rows.getString("detail"));
        entry.setTimestamp(dateTime(rows, "timestamp"));
        return entry;
    }
}
