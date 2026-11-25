package com.hkust.marketplace.repository.jdbc;

import com.hkust.marketplace.db.DataAccessException;
import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.repository.DealRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The {@code deals} table of 9.3.4.
 *
 * <p>Date ranges compare the first ten characters of the timestamp column, which for ISO-8601 text
 * is the calendar date: the text was written so that it sorts as time (9.3.10), and taking the date
 * part keeps "up to and including this day" meaning what a filter field says. Comparing the whole
 * timestamp to a bare date would silently drop everything after midnight of the last day.
 */
public final class JdbcDealRepository extends JdbcRepository implements DealRepository {

    private static final String COLUMNS = "id, listing_id, listing_title, buyer_id, buyer_username, "
            + "seller_id, seller_username, deal_type, status, offer_price, borrow_start, borrow_end, "
            + "created_at, completed_at, rated, return_due_at";

    private static final String INSERT = "INSERT INTO deals (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, "
            + "?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE = "UPDATE deals SET listing_id = ?, listing_title = ?, "
            + "buyer_id = ?, buyer_username = ?, seller_id = ?, seller_username = ?, deal_type = ?, "
            + "status = ?, offer_price = ?, borrow_start = ?, borrow_end = ?, created_at = ?, "
            + "completed_at = ?, rated = ?, return_due_at = ? WHERE id = ?";

    /**
     * @param database the open database
     */
    public JdbcDealRepository(Database database) {
        super(database);
    }

    @Override
    public List<Deal> getAllDeals() {
        return query("SELECT " + COLUMNS + " FROM deals ORDER BY created_at DESC",
                JdbcDealRepository::map);
    }

    @Override
    public List<Deal> getDealsForBuyerId(String buyerId) {
        if (buyerId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM deals WHERE buyer_id = ? ORDER BY created_at DESC",
                JdbcDealRepository::map, buyerId);
    }

    @Override
    public List<Deal> getDealsForUserId(String userId) {
        if (userId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM deals WHERE buyer_id = ? OR seller_id = ?"
                + " ORDER BY created_at DESC", JdbcDealRepository::map, userId, userId);
    }

    @Override
    public List<Deal> getDealsForListingId(String listingId) {
        if (listingId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM deals WHERE listing_id = ?"
                + " ORDER BY created_at DESC", JdbcDealRepository::map, listingId);
    }

    @Override
    public long countFinishedDealsForUserId(String userId) {
        if (userId == null) {
            return 0;
        }
        return count("SELECT COUNT(*) FROM deals WHERE (buyer_id = ? OR seller_id = ?)"
                + " AND status = ?", userId, userId, name(DealStatus.COMPLETED));
    }

    @Override
    public List<Deal> getDealsFiltered(ListingType type, DealStatus status, String buyerId,
                                       String sellerId, LocalDate from, LocalDate to,
                                       String keyword) {
        StringBuilder where = new StringBuilder();
        List<Object> params = new ArrayList<>();
        if (type != null) {
            and(where, "deal_type = ?");
            params.add(name(type));
        }
        if (status != null) {
            and(where, "status = ?");
            params.add(name(status));
        }
        if (buyerId != null && !buyerId.isBlank()) {
            and(where, "buyer_id = ?");
            params.add(buyerId);
        }
        if (sellerId != null && !sellerId.isBlank()) {
            and(where, "seller_id = ?");
            params.add(sellerId);
        }
        if (from != null) {
            and(where, "substr(created_at, 1, 10) >= ?");
            params.add(from.toString());
        }
        if (to != null) {
            and(where, "substr(created_at, 1, 10) <= ?");
            params.add(to.toString());
        }
        /* 3.5.3 The keyword covers the title and both usernames (UC-A3 3.1.2). The three columns are
         * one condition inside one pair of brackets, not three separate and(...) calls: three calls
         * would combine with the other filters as OR and return rows the user excluded. The columns
         * are the *_username text rather than the ids, so a deal stays searchable by the name it was
         * traded under after the account is gone (BR-27). */
        String pattern = contains(keyword);
        if (pattern != null) {
            and(where, "(lower(listing_title) LIKE ? OR lower(buyer_username) LIKE ?"
                    + " OR lower(seller_username) LIKE ?)");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        return query("SELECT " + COLUMNS + " FROM deals" + where + " ORDER BY created_at DESC",
                JdbcDealRepository::map, params.toArray());
    }

    @Override
    public Optional<Deal> findById(String id) {
        return queryOne("SELECT " + COLUMNS + " FROM deals WHERE id = ?", JdbcDealRepository::map, id);
    }

    @Override
    public void insert(Deal deal) {
        database.inTransaction(connection -> {
            if (deal.getId() == null) {
                deal.setId(ids.nextId("deal"));
            }
            update(INSERT,
                    deal.getId(), deal.getListingId(), deal.getListingTitle(), deal.getBuyerId(),
                    deal.getBuyerUsername(), deal.getSellerId(), deal.getSellerUsername(),
                    name(deal.getDealType()), name(deal.getStatus()), deal.getOfferPrice(),
                    iso(deal.getBorrowStart()), iso(deal.getBorrowEnd()), iso(deal.getCreatedAt()),
                    iso(deal.getCompletedAt()), flagValue(deal.isRated()), iso(deal.getReturnDueAt()));
        });
    }

    @Override
    public void update(Deal deal) {
        if (deal == null || deal.getId() == null) {
            throw new IllegalArgumentException("Writing back a deal needs the id of a stored row.");
        }
        int touched = update(UPDATE,
                deal.getListingId(), deal.getListingTitle(), deal.getBuyerId(),
                deal.getBuyerUsername(), deal.getSellerId(), deal.getSellerUsername(),
                name(deal.getDealType()), name(deal.getStatus()), deal.getOfferPrice(),
                iso(deal.getBorrowStart()), iso(deal.getBorrowEnd()), iso(deal.getCreatedAt()),
                iso(deal.getCompletedAt()), flagValue(deal.isRated()), iso(deal.getReturnDueAt()),
                deal.getId());
        if (touched == 0) {
            throw new DataAccessException("No deal with id " + deal.getId() + " to write back.");
        }
    }

    private static Deal map(ResultSet rows) throws SQLException {
        Deal deal = new Deal();
        deal.setId(rows.getString("id"));
        deal.setListingId(rows.getString("listing_id"));
        deal.setListingTitle(rows.getString("listing_title"));
        deal.setBuyerId(rows.getString("buyer_id"));
        deal.setBuyerUsername(rows.getString("buyer_username"));
        deal.setSellerId(rows.getString("seller_id"));
        deal.setSellerUsername(rows.getString("seller_username"));
        deal.setDealType(enumValue(ListingType.class, rows, "deal_type"));
        deal.setStatus(enumValue(DealStatus.class, rows, "status"));
        deal.setOfferPrice(number(rows, "offer_price"));
        deal.setBorrowStart(date(rows, "borrow_start"));
        deal.setBorrowEnd(date(rows, "borrow_end"));
        deal.setCreatedAt(dateTime(rows, "created_at"));
        deal.setCompletedAt(dateTime(rows, "completed_at"));
        deal.setRated(flag(rows, "rated"));
        deal.setReturnDueAt(dateTime(rows, "return_due_at"));
        return deal;
    }
}
