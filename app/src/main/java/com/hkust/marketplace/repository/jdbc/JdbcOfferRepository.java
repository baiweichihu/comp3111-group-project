package com.hkust.marketplace.repository.jdbc;

import com.hkust.marketplace.db.DataAccessException;
import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.Offer;
import com.hkust.marketplace.models.OfferStatus;
import com.hkust.marketplace.repository.OfferRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The {@code offers} table.
 *
 * <p>{@link #getOpenOffersForListing(String)} writes the definition of "open" out as a WHERE clause
 * rather than filtering in Java: the takedown of a listing declines exactly these rows (BR-23), and
 * a condition that runs in the database is one that the indexes of 9.3.9 can serve.
 */
public final class JdbcOfferRepository extends JdbcRepository implements OfferRepository {

    private static final String COLUMNS = "id, listing_id, listing_title, buyer_id, buyer_username, "
            + "seller_id, seller_username, kind, price, began_borrow_date, borrow_start_at, "
            + "borrow_end_at, created_at, status";

    private static final String INSERT = "INSERT INTO offers (" + COLUMNS + ") VALUES (?, ?, ?, ?, "
            + "?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE = "UPDATE offers SET listing_id = ?, listing_title = ?, "
            + "buyer_id = ?, buyer_username = ?, seller_id = ?, seller_username = ?, kind = ?, "
            + "price = ?, began_borrow_date = ?, borrow_start_at = ?, borrow_end_at = ?, "
            + "created_at = ?, status = ? WHERE id = ?";

    /**
     * @param database the open database
     */
    public JdbcOfferRepository(Database database) {
        super(database);
    }

    @Override
    public List<Offer> getAllOffers() {
        return query("SELECT " + COLUMNS + " FROM offers ORDER BY created_at DESC",
                JdbcOfferRepository::map);
    }

    @Override
    public List<Offer> getOffersForListing(String listingId) {
        if (listingId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM offers WHERE listing_id = ?"
                + " ORDER BY created_at DESC", JdbcOfferRepository::map, listingId);
    }

    @Override
    public List<Offer> getOpenOffersForListing(String listingId) {
        if (listingId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM offers WHERE listing_id = ? AND status IN (?, ?)"
                        + " ORDER BY created_at DESC", JdbcOfferRepository::map, listingId,
                name(OfferStatus.PENDING), name(OfferStatus.COUNTERED));
    }

    @Override
    public List<Offer> getOffersForUserId(String userId) {
        if (userId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM offers WHERE buyer_id = ? OR seller_id = ?"
                + " ORDER BY created_at DESC", JdbcOfferRepository::map, userId, userId);
    }

    @Override
    public Optional<Offer> findById(String id) {
        return queryOne("SELECT " + COLUMNS + " FROM offers WHERE id = ?", JdbcOfferRepository::map, id);
    }

    @Override
    public void insert(Offer offer) {
        database.inTransaction(connection -> {
            if (offer.getId() == null) {
                offer.setId(ids.nextId("offer"));
            }
            update(INSERT,
                    offer.getId(), offer.getListingId(), offer.getListingTitle(), offer.getBuyerId(),
                    offer.getBuyerUsername(), offer.getSellerId(), offer.getSellerUsername(),
                    name(offer.getKind()), offer.getPrice(), iso(offer.getBeganBorrowDate()),
                    iso(offer.getBorrowStartAt()), iso(offer.getBorrowEndAt()),
                    iso(offer.getCreatedAt()), name(offer.getStatus()));
        });
    }

    @Override
    public void update(Offer offer) {
        if (offer == null || offer.getId() == null) {
            throw new IllegalArgumentException("Writing back an offer needs the id of a stored row.");
        }
        int touched = update(UPDATE,
                offer.getListingId(), offer.getListingTitle(), offer.getBuyerId(),
                offer.getBuyerUsername(), offer.getSellerId(), offer.getSellerUsername(),
                name(offer.getKind()), offer.getPrice(), iso(offer.getBeganBorrowDate()),
                iso(offer.getBorrowStartAt()), iso(offer.getBorrowEndAt()),
                iso(offer.getCreatedAt()), name(offer.getStatus()), offer.getId());
        if (touched == 0) {
            throw new DataAccessException("No offer with id " + offer.getId() + " to write back.");
        }
    }

    @Override
    public void removeForUserId(String userId) {
        if (userId == null) {
            return;
        }
        update("DELETE FROM offers WHERE buyer_id = ? OR seller_id = ?", userId, userId);
    }

    private static Offer map(ResultSet rows) throws SQLException {
        Offer offer = new Offer();
        offer.setId(rows.getString("id"));
        offer.setListingId(rows.getString("listing_id"));
        offer.setListingTitle(rows.getString("listing_title"));
        offer.setBuyerId(rows.getString("buyer_id"));
        offer.setBuyerUsername(rows.getString("buyer_username"));
        offer.setSellerId(rows.getString("seller_id"));
        offer.setSellerUsername(rows.getString("seller_username"));
        offer.setKind(enumValue(ListingType.class, rows, "kind"));
        offer.setPrice(number(rows, "price"));
        offer.setBeganBorrowDate(date(rows, "began_borrow_date"));
        offer.setBorrowStartAt(dateTime(rows, "borrow_start_at"));
        offer.setBorrowEndAt(dateTime(rows, "borrow_end_at"));
        offer.setCreatedAt(dateTime(rows, "created_at"));
        offer.setStatus(enumValue(OfferStatus.class, rows, "status"));
        return offer;
    }
}
