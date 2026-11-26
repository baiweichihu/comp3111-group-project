package com.hkust.marketplace.repository.jdbc;

import com.hkust.marketplace.db.DataAccessException;
import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.Review;
import com.hkust.marketplace.repository.ReviewRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The {@code reviews} table of 9.3.5.
 *
 * <p>The visible-only read and the read that keeps hidden reviews are two separate statements here
 * rather than one with a flag, because a caller that gets this wrong shows hidden reviews on a
 * seller's page (BR-28). Two names make the choice visible at the call site.
 */
public final class JdbcReviewRepository extends JdbcRepository implements ReviewRepository {

    private static final String COLUMNS = "id, deal_id, listing_title, seller_id, seller_username, "
            + "buyer_id, buyer_username, rating, comment, seller_reply, flagged, flag_reason, hidden, "
            + "hidden_reason, hidden_at, hidden_by, created_at";

    private static final String INSERT = "INSERT INTO reviews (" + COLUMNS + ") VALUES (?, ?, ?, ?, "
            + "?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE = "UPDATE reviews SET deal_id = ?, listing_title = ?, "
            + "seller_id = ?, seller_username = ?, buyer_id = ?, buyer_username = ?, rating = ?, "
            + "comment = ?, seller_reply = ?, flagged = ?, flag_reason = ?, hidden = ?, "
            + "hidden_reason = ?, hidden_at = ?, hidden_by = ?, created_at = ? WHERE id = ?";

    /**
     * @param database the open database
     */
    public JdbcReviewRepository(Database database) {
        super(database);
    }

    @Override
    public List<Review> getAllReviews() {
        return query("SELECT " + COLUMNS + " FROM reviews ORDER BY created_at DESC",
                JdbcReviewRepository::map);
    }

    @Override
    public List<Review> getReviewsForSellerId(String sellerId) {
        if (sellerId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM reviews WHERE seller_id = ? AND hidden = 0"
                + " ORDER BY created_at DESC", JdbcReviewRepository::map, sellerId);
    }

    @Override
    public List<Review> getReviewsReceivedBySellerId(String sellerId) {
        if (sellerId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM reviews WHERE seller_id = ?"
                + " ORDER BY created_at DESC", JdbcReviewRepository::map, sellerId);
    }

    @Override
    public List<Review> getReviewsWrittenByBuyerId(String buyerId) {
        if (buyerId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM reviews WHERE buyer_id = ?"
                + " ORDER BY created_at DESC", JdbcReviewRepository::map, buyerId);
    }

    /* 3.5.5 No hidden = 0 here: the administrator sees hidden reviews too (BR-28). deal_id carries no
     * index; the table is small enough that a scan is cheaper than the migration it would take. */
    @Override
    public List<Review> getReviewsForDealId(String dealId) {
        if (dealId == null) {
            return new ArrayList<>();
        }
        return query("SELECT " + COLUMNS + " FROM reviews WHERE deal_id = ?"
                + " ORDER BY created_at DESC", JdbcReviewRepository::map, dealId);
    }
    @Override
    public List<Review> getReviewsFiltered(String sellerId, String buyerId, Integer rating,
                                           LocalDate from, LocalDate to) {
        StringBuilder where = new StringBuilder();
        List<Object> params = new ArrayList<>();
        if (sellerId != null && !sellerId.isBlank()) {
            and(where, "seller_id = ?");
            params.add(sellerId);
        }
        if (buyerId != null && !buyerId.isBlank()) {
            and(where, "buyer_id = ?");
            params.add(buyerId);
        }
        if (rating != null) {
            and(where, "rating = ?");
            params.add(rating);
        }
        if (from != null) {
            and(where, "substr(created_at, 1, 10) >= ?");
            params.add(from.toString());
        }
        if (to != null) {
            and(where, "substr(created_at, 1, 10) <= ?");
            params.add(to.toString());
        }
        return query("SELECT " + COLUMNS + " FROM reviews" + where + " ORDER BY created_at DESC",
                JdbcReviewRepository::map, params.toArray());
    }

    @Override
    public Optional<Review> findById(String id) {
        return queryOne("SELECT " + COLUMNS + " FROM reviews WHERE id = ?",
                JdbcReviewRepository::map, id);
    }

    @Override
    public void insert(Review review) {
        database.inTransaction(connection -> {
            if (review.getId() == null) {
                review.setId(ids.nextId("review"));
            }
            update(INSERT,
                    review.getId(), review.getDealId(), review.getListingTitle(),
                    review.getSellerId(), review.getSellerUsername(), review.getBuyerId(),
                    review.getBuyerUsername(), review.getRating(), review.getComment(),
                    review.getSellerReply(), flagValue(review.isFlagged()), review.getFlagReason(),
                    flagValue(review.isHidden()),
                    review.getHiddenReason(), iso(review.getHiddenAt()), review.getHiddenBy(),
                    iso(review.getCreatedAt()));
        });
    }

    @Override
    public void update(Review review) {
        if (review == null || review.getId() == null) {
            throw new IllegalArgumentException("Writing back a review needs the id of a stored row.");
        }
        int touched = update(UPDATE,
                review.getDealId(), review.getListingTitle(), review.getSellerId(),
                review.getSellerUsername(), review.getBuyerId(), review.getBuyerUsername(),
                review.getRating(), review.getComment(), review.getSellerReply(),
                flagValue(review.isFlagged()), review.getFlagReason(), flagValue(review.isHidden()),
                review.getHiddenReason(), iso(review.getHiddenAt()), review.getHiddenBy(),
                iso(review.getCreatedAt()), review.getId());
        if (touched == 0) {
            throw new DataAccessException("No review with id " + review.getId() + " to write back.");
        }
    }

    private static Review map(ResultSet rows) throws SQLException {
        Review review = new Review();
        review.setId(rows.getString("id"));
        review.setDealId(rows.getString("deal_id"));
        review.setListingTitle(rows.getString("listing_title"));
        review.setSellerId(rows.getString("seller_id"));
        review.setSellerUsername(rows.getString("seller_username"));
        review.setBuyerId(rows.getString("buyer_id"));
        review.setBuyerUsername(rows.getString("buyer_username"));
        review.setRating(rows.getInt("rating"));
        review.setComment(rows.getString("comment"));
        review.setSellerReply(rows.getString("seller_reply"));
        review.setFlagged(flag(rows, "flagged"));
        review.setFlagReason(rows.getString("flag_reason"));
        review.setHidden(flag(rows, "hidden"));
        review.setHiddenReason(rows.getString("hidden_reason"));
        review.setHiddenAt(dateTime(rows, "hidden_at"));
        review.setHiddenBy(rows.getString("hidden_by"));
        review.setCreatedAt(dateTime(rows, "created_at"));
        return review;
    }
}
