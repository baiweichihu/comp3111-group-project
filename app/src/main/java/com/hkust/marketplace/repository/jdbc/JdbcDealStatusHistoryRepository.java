package com.hkust.marketplace.repository.jdbc;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.DealStatusChange;
import com.hkust.marketplace.repository.DealStatusHistoryRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * The {@code deal_status_history} table (9.12).
 *
 * <p>Two statements, an INSERT and a SELECT of one deal's rows. The missing two are the guarantee,
 * as in {@link JdbcAuditRepository}: no code path can rewrite a transition, so the rows are the life
 * of the trade rather than the latest opinion about it.
 *
 * <p>Rows are ordered by {@code changed_at} and then by insertion order. Two transitions of one deal
 * can happen within the same second, and the identifier is text, so ordering by it would put
 * {@code DH10} before {@code DH2}; {@code rowid} breaks the tie in the order the rows arrived, which
 * is the order the changes were made in.
 */
public final class JdbcDealStatusHistoryRepository extends JdbcRepository
        implements DealStatusHistoryRepository {

    private static final String COLUMNS = "id, deal_id, status, changed_at, actor_username";

    private static final String INSERT = "INSERT INTO deal_status_history (" + COLUMNS
            + ") VALUES (?, ?, ?, ?, ?)";

    /**
     * @param database the open database
     */
    public JdbcDealStatusHistoryRepository(Database database) {
        super(database);
    }

    @Override
    public List<DealStatusChange> getForDealId(String dealId) {
        if (dealId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM deal_status_history WHERE deal_id = ?"
                        + " ORDER BY changed_at ASC, rowid ASC",
                JdbcDealStatusHistoryRepository::map, dealId);
    }

    @Override
    public void insert(DealStatusChange change) {
        database.inTransaction(connection -> {
            if (change.getId() == null) {
                change.setId(ids.nextId("history"));
            }
            update(INSERT,
                    change.getId(), change.getDealId(), name(change.getStatus()),
                    iso(change.getChangedAt()), change.getActorUsername());
        });
    }

    private static DealStatusChange map(ResultSet rows) throws SQLException {
        DealStatusChange change = new DealStatusChange();
        change.setId(rows.getString("id"));
        change.setDealId(rows.getString("deal_id"));
        change.setStatus(enumValue(DealStatus.class, rows, "status"));
        change.setChangedAt(dateTime(rows, "changed_at"));
        change.setActorUsername(rows.getString("actor_username"));
        return change;
    }
}
