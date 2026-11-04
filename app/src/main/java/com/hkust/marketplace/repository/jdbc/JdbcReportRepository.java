package com.hkust.marketplace.repository.jdbc;

import com.hkust.marketplace.db.DataAccessException;
import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.ListingReport;
import com.hkust.marketplace.models.ListingReportStatus;
import com.hkust.marketplace.repository.ReportRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The {@code listing_reports} table of 9.3.7.
 *
 * <p>Open reports are ordered oldest first, because the queue of 3.9.2 is worked from the front: a
 * complaint that has waited longest is the one to decide next.
 */
public final class JdbcReportRepository extends JdbcRepository implements ReportRepository {

    private static final String COLUMNS = "id, listing_id, listing_title, seller_id, seller_username, "
            + "buyer_id, buyer_username, reason, status, created_at, handled_at, handled_by";

    private static final String INSERT = "INSERT INTO listing_reports (" + COLUMNS + ") VALUES "
            + "(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE = "UPDATE listing_reports SET listing_id = ?, "
            + "listing_title = ?, seller_id = ?, seller_username = ?, buyer_id = ?, "
            + "buyer_username = ?, reason = ?, status = ?, created_at = ?, handled_at = ?, "
            + "handled_by = ? WHERE id = ?";

    /**
     * @param database the open database
     */
    public JdbcReportRepository(Database database) {
        super(database);
    }

    @Override
    public List<ListingReport> getOpenReports() {
        return query("SELECT " + COLUMNS + " FROM listing_reports WHERE status = ?"
                + " ORDER BY created_at ASC", JdbcReportRepository::map,
                name(ListingReportStatus.OPEN));
    }

    @Override
    public List<ListingReport> getReportsForListing(String listingId) {
        if (listingId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM listing_reports WHERE listing_id = ?"
                + " ORDER BY created_at DESC", JdbcReportRepository::map, listingId);
    }

    @Override
    public long countOpenReports() {
        return count("SELECT COUNT(*) FROM listing_reports WHERE status = ?",
                name(ListingReportStatus.OPEN));
    }

    @Override
    public long countOpenReportsForListing(String listingId) {
        if (listingId == null) {
            return 0;
        }
        return count("SELECT COUNT(*) FROM listing_reports WHERE listing_id = ? AND status = ?",
                listingId, name(ListingReportStatus.OPEN));
    }

    @Override
    public boolean hasOpenReport(String buyerId, String listingId) {
        if (buyerId == null || listingId == null) {
            return false;
        }
        return count("SELECT COUNT(*) FROM listing_reports WHERE buyer_id = ? AND listing_id = ?"
                + " AND status = ?", buyerId, listingId, name(ListingReportStatus.OPEN)) > 0;
    }

    @Override
    public Optional<ListingReport> findById(String id) {
        return queryOne("SELECT " + COLUMNS + " FROM listing_reports WHERE id = ?",
                JdbcReportRepository::map, id);
    }

    @Override
    public void insert(ListingReport report) {
        database.inTransaction(connection -> {
            if (report.getId() == null) {
                report.setId(ids.nextId("report"));
            }
            update(INSERT,
                    report.getId(), report.getListingId(), report.getListingTitle(),
                    report.getSellerId(), report.getSellerUsername(), report.getBuyerId(),
                    report.getBuyerUsername(), report.getReason(), name(report.getStatus()),
                    iso(report.getCreatedAt()), iso(report.getHandledAt()),
                    report.getHandledBy());
        });
    }

    @Override
    public void update(ListingReport report) {
        if (report == null || report.getId() == null) {
            throw new IllegalArgumentException("Writing back a report needs the id of a stored row.");
        }
        int touched = update(UPDATE,
                report.getListingId(), report.getListingTitle(), report.getSellerId(),
                report.getSellerUsername(), report.getBuyerId(), report.getBuyerUsername(),
                report.getReason(), name(report.getStatus()), iso(report.getCreatedAt()),
                iso(report.getHandledAt()), report.getHandledBy(), report.getId());
        if (touched == 0) {
            throw new DataAccessException("No report with id " + report.getId() + " to write back.");
        }
    }

    private static ListingReport map(ResultSet rows) throws SQLException {
        ListingReport report = new ListingReport();
        report.setId(rows.getString("id"));
        report.setListingId(rows.getString("listing_id"));
        report.setListingTitle(rows.getString("listing_title"));
        report.setSellerId(rows.getString("seller_id"));
        report.setSellerUsername(rows.getString("seller_username"));
        report.setBuyerId(rows.getString("buyer_id"));
        report.setBuyerUsername(rows.getString("buyer_username"));
        report.setReason(rows.getString("reason"));
        report.setStatus(enumValue(ListingReportStatus.class, rows, "status"));
        report.setCreatedAt(dateTime(rows, "created_at"));
        report.setHandledAt(dateTime(rows, "handled_at"));
        report.setHandledBy(rows.getString("handled_by"));
        return report;
    }
}
