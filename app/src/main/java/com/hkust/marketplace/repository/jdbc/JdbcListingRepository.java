package com.hkust.marketplace.repository.jdbc;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.repository.ListingRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The {@code listings} and {@code listing_photos} tables of 9.3.2 / 9.3.3.
 *
 * <p>A listing is never handed out without its photo paths: the review queue shows a thumbnail on
 * every card (3.2.2), so a listing that arrives without its photos would send the screens looking
 * again. The photos of a whole page are fetched with one extra query over the identifiers of that
 * page, rather than one query per listing.
 *
 * <p>Writing a listing and writing its photos happen in one transaction: a listing whose photos
 * failed halfway would show the wrong pictures, which is worse than not being saved at all.
 */
public final class JdbcListingRepository extends JdbcRepository implements ListingRepository {

    private static final String COLUMNS = "id, title, description, category, type, status, "
            + "item_condition, price, lending_days, meetup_location, seller_id, seller_username, "
            + "seller_full_name, posted_at, reviewed_at, reviewed_by, rejection_reason, "
            + "removed_reason, removed_at, removed_by, created_by_admin, created_by, view_count";

    private static final String INSERT = "INSERT INTO listings (" + COLUMNS + ") VALUES (?, ?, ?, ?, "
            + "?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE = "UPDATE listings SET title = ?, description = ?, "
            + "category = ?, type = ?, status = ?, item_condition = ?, price = ?, lending_days = ?, "
            + "meetup_location = ?, seller_id = ?, seller_username = ?, seller_full_name = ?, "
            + "posted_at = ?, reviewed_at = ?, reviewed_by = ?, rejection_reason = ?, "
            + "removed_reason = ?, removed_at = ?, removed_by = ?, created_by_admin = ?, "
            + "created_by = ?, view_count = ? WHERE id = ?";

    /**
     * @param database the open database
     */
    public JdbcListingRepository(Database database) {
        super(database);
    }

    @Override
    public List<Listing> getAllListings() {
        return withPhotos(query("SELECT " + COLUMNS + " FROM listings ORDER BY posted_at DESC",
                JdbcListingRepository::map));
    }

    @Override
    public List<Listing> getLiveListings() {
        return withPhotos(query("SELECT " + COLUMNS + " FROM listings WHERE status = ?"
                + " ORDER BY posted_at DESC", JdbcListingRepository::map, name(ListingStatus.LIVE)));
    }

    @Override
    public List<Listing> getPendingListings() {
        return withPhotos(query("SELECT " + COLUMNS + " FROM listings WHERE status = ?"
                        + " ORDER BY posted_at ASC", JdbcListingRepository::map,
                name(ListingStatus.PENDING_REVIEW)));
    }

    @Override
    public List<Listing> getListingsBySellerId(String sellerId) {
        if (sellerId == null) {
            return new ArrayList<>();
        }
        return withPhotos(query("SELECT " + COLUMNS + " FROM listings WHERE seller_id = ?"
                + " ORDER BY posted_at DESC", JdbcListingRepository::map, sellerId));
    }

    @Override
    public long countListingsBySellerId(String sellerId, ListingStatus status) {
        if (sellerId == null) {
            return 0;
        }
        if (status == null) {
            return count("SELECT COUNT(*) FROM listings WHERE seller_id = ?", sellerId);
        }
        return count("SELECT COUNT(*) FROM listings WHERE seller_id = ? AND status = ?",
                sellerId, name(status));
    }

    @Override
    public List<Listing> getListingsFiltered(ListingStatus status, ListingType type, String category,
                                             String sellerId, String keyword) {
        StringBuilder where = new StringBuilder();
        List<Object> params = new ArrayList<>();
        if (status != null) {
            and(where, "status = ?");
            params.add(name(status));
        }
        if (type != null) {
            and(where, "type = ?");
            params.add(name(type));
        }
        if (category != null && !category.isBlank()) {
            and(where, "category = ?");
            params.add(category);
        }
        if (sellerId != null && !sellerId.isBlank()) {
            and(where, "seller_id = ?");
            params.add(sellerId);
        }
        String pattern = contains(keyword);
        if (pattern != null) {
            and(where, "(lower(title) LIKE ? OR lower(description) LIKE ?)");
            params.add(pattern);
            params.add(pattern);
        }
        return withPhotos(query("SELECT " + COLUMNS + " FROM listings" + where
                + " ORDER BY posted_at DESC", JdbcListingRepository::map, params.toArray()));
    }

    @Override
    public Optional<Listing> findById(String id) {
        List<Listing> found = query("SELECT " + COLUMNS + " FROM listings WHERE id = ?",
                JdbcListingRepository::map, id);
        return found.isEmpty() ? Optional.empty() : Optional.of(withPhotos(found).get(0));
    }

    @Override
    public void insert(Listing listing) {
        database.inTransaction(connection -> {
            if (listing.getId() == null) {
                listing.setId(ids.nextId("listing"));
            }
            update(INSERT,
                    listing.getId(), listing.getTitle(), listing.getDescription(),
                    listing.getCategory(), name(listing.getType()), name(listing.getStatus()),
                    listing.getCondition(), listing.getPrice(), listing.getLendingDays(),
                    listing.getMeetupLocation(), listing.getSellerId(),
                    listing.getSellerUsername(), listing.getSellerFullName(),
                    iso(listing.getPostedAt()), iso(listing.getReviewedAt()),
                    listing.getReviewedBy(), listing.getRejectionReason(),
                    listing.getRemovedReason(), iso(listing.getRemovedAt()),
                    listing.getRemovedBy(), flagValue(listing.isCreatedByAdmin()),
                    listing.getCreatedBy(), listing.getViewCount());
            writePhotos(listing);
        });
    }

    @Override
    public void update(Listing listing) {
        database.inTransaction(connection -> {
            update(UPDATE,
                    listing.getTitle(), listing.getDescription(), listing.getCategory(),
                    name(listing.getType()), name(listing.getStatus()), listing.getCondition(),
                    listing.getPrice(), listing.getLendingDays(), listing.getMeetupLocation(),
                    listing.getSellerId(), listing.getSellerUsername(), listing.getSellerFullName(),
                    iso(listing.getPostedAt()), iso(listing.getReviewedAt()),
                    listing.getReviewedBy(), listing.getRejectionReason(),
                    listing.getRemovedReason(), iso(listing.getRemovedAt()),
                    listing.getRemovedBy(), flagValue(listing.isCreatedByAdmin()),
                    listing.getCreatedBy(), listing.getViewCount(), listing.getId());
            writePhotos(listing);
        });
    }

    @Override
    public void removeById(String id) {
        update("DELETE FROM listings WHERE id = ?", id);
    }

    @Override
    public void incrementViewCount(String id) {
        update("UPDATE listings SET view_count = view_count + 1 WHERE id = ?", id);
    }

    @Override
    public boolean changeStatusIf(String listingId, ListingStatus expected, ListingStatus next) {
        if (listingId == null || expected == null || next == null) {
            return false;
        }
        return update("UPDATE listings SET status = ? WHERE id = ? AND status = ?",
                name(next), listingId, name(expected)) == 1;
    }

    /* Replacing the photos wholesale rather than working out what moved: there are at most six of
     * them (2.1.1), and the reordering an edit can produce is not worth a diff to compute. */
    private void writePhotos(Listing listing) {
        update("DELETE FROM listing_photos WHERE listing_id = ?", listing.getId());
        List<String> paths = listing.getPhotoPaths();
        if (paths == null) {
            return;
        }
        for (int position = 0; position < paths.size(); position++) {
            update("INSERT INTO listing_photos (listing_id, position, path) VALUES (?, ?, ?)",
                    listing.getId(), position, paths.get(position));
        }
    }

    private List<Listing> withPhotos(List<Listing> listings) {
        if (listings.isEmpty()) {
            return listings;
        }
        String placeholders = String.join(", ", Collections.nCopies(listings.size(), "?"));
        Object[] keys = listings.stream().map(Listing::getId).toArray();
        List<String[]> rows = query(
                "SELECT listing_id, path FROM listing_photos WHERE listing_id IN (" + placeholders
                        + ") ORDER BY listing_id, position",
                photo -> new String[]{photo.getString("listing_id"), photo.getString("path")}, keys);

        Map<String, List<String>> byListing = new HashMap<>();
        for (String[] row : rows) {
            byListing.computeIfAbsent(row[0], key -> new ArrayList<>()).add(row[1]);
        }
        for (Listing listing : listings) {
            listing.setPhotoPaths(byListing.getOrDefault(listing.getId(), new ArrayList<>()));
        }
        return listings;
    }

    private static Listing map(ResultSet rows) throws SQLException {
        Listing listing = new Listing();
        listing.setId(rows.getString("id"));
        listing.setTitle(rows.getString("title"));
        listing.setDescription(rows.getString("description"));
        listing.setCategory(rows.getString("category"));
        listing.setType(enumValue(ListingType.class, rows, "type"));
        listing.setStatus(enumValue(ListingStatus.class, rows, "status"));
        listing.setCondition(rows.getString("item_condition"));
        listing.setPrice(number(rows, "price"));
        listing.setLendingDays(integer(rows, "lending_days"));
        listing.setMeetupLocation(rows.getString("meetup_location"));
        listing.setSellerId(rows.getString("seller_id"));
        listing.setSellerUsername(rows.getString("seller_username"));
        listing.setSellerFullName(rows.getString("seller_full_name"));
        listing.setPostedAt(dateTime(rows, "posted_at"));
        listing.setReviewedAt(dateTime(rows, "reviewed_at"));
        listing.setReviewedBy(rows.getString("reviewed_by"));
        listing.setRejectionReason(rows.getString("rejection_reason"));
        listing.setRemovedReason(rows.getString("removed_reason"));
        listing.setRemovedAt(dateTime(rows, "removed_at"));
        listing.setRemovedBy(rows.getString("removed_by"));
        listing.setCreatedByAdmin(flag(rows, "created_by_admin"));
        listing.setCreatedBy(rows.getString("created_by"));
        listing.setViewCount(rows.getInt("view_count"));
        return listing;
    }
}
