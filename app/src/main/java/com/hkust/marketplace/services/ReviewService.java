package com.hkust.marketplace.services;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.models.Review;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.ReviewRepository;
import com.hkust.marketplace.repository.UserRepository;
import com.hkust.marketplace.utils.AdminGuard;
import com.hkust.marketplace.utils.SessionManager;
import com.hkust.marketplace.validation.ReasonValidator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Rating rules for the admin portal (9.5.6, Task 3.8).
 *
 * <p>A review is never deleted, only hidden (BR-28): hiding keeps the row, records why it was
 * hidden and by whom, and takes it out of the seller's average. Restoring clears the flag and puts
 * it back. Both actions recalculate the average, so the number a buyer sees is always the mean of
 * the reviews that are currently visible and never a figure that was correct once.
 *
 * <p>Hiding and restoring each write two tables — the review and the seller's average — so they run
 * in one transaction (9.5.9). A review marked hidden while the average still counts it would be the
 * one inconsistency a reader would notice immediately.
 *
 * <p>No JavaFX type appears here (9.5.10).
 */
public final class ReviewService {

    public static final int MAX_SELLER_REPLY_LENGTH = 1000;

    private final Database database;
    private final ReviewRepository reviews;
    private final UserRepository users;
    private final NotificationService notifications;

    /**
     * @param database      the open database, used for the transactions of this service
     * @param reviews       the ratings
     * @param users         accounts, written back with the recalculated average
     * @param notifications the board the decision is announced on
     */
    public ReviewService(Database database, ReviewRepository reviews, UserRepository users,
                         NotificationService notifications) {
        this.database = database;
        this.reviews = reviews;
        this.users = users;
        this.notifications = notifications;
    }

    /* 2.2.1 Hiding and restoring are administrator actions: the guard runs before the review is
     * read, so its refusals cannot be used to probe which ratings exist or which are hidden. */
    /**
     * Hides a review (3.8, BR-19, BR-20, BR-28).
     *
     * <p>The reason is required and stored with the review, because it is what both parties are
     * told. The average of the seller is recalculated without this review, and both the buyer who
     * wrote it and the seller are notified.
     *
     * @param reviewId      the review, may be null
     * @param reason        why it was hidden, may be null
     * @param adminUsername the administrator deciding
     * @return {@link ServiceResult#ok()} once the review is hidden and the average recalculated
     */
    public ServiceResult hide(String reviewId, String reason, String adminUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<Review> found = reviews.findById(reviewId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no review with the id " + reviewId + ".");
        }
        Review review = found.get();
        if (review.isHidden()) {
            return ServiceResult.refused("Review " + review.getId() + " is already hidden.");
        }
        Optional<String> reasonFailure = ReasonValidator.validate(reason);
        if (reasonFailure.isPresent()) {
            return ServiceResult.refused(reasonFailure.get());
        }

        String trimmedReason = reason.trim();
        database.inTransaction(connection -> {
            review.setHidden(true);
            review.setHiddenReason(trimmedReason);
            review.setHiddenAt(LocalDateTime.now());
            review.setHiddenBy(adminUsername);
            reviews.update(review);
            recalculateSellerRating(review.getSellerId());
        });

        String body = "A rating you are part of was hidden: " + trimmedReason;
        notifications.send(review.getSellerUsername(), "Rating hidden", body,
                NotificationCategory.RATING, "review", review.getId());
        notifications.send(review.getBuyerUsername(), "Rating hidden", body,
                NotificationCategory.RATING, "review", review.getId());
        return ServiceResult.ok();
    }

    /**
     * Restores a hidden review (3.8, BR-20, BR-28).
     *
     * <p>No reason is required, because the decision being undone has already been explained. The
     * flag and the reason that went with it are cleared, and the average counts the review again.
     *
     * @param reviewId      the review, may be null
     * @param adminUsername the administrator deciding
     * @return {@link ServiceResult#ok()} once the review is visible and the average recalculated
     */
    public ServiceResult restore(String reviewId, String adminUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<Review> found = reviews.findById(reviewId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no review with the id " + reviewId + ".");
        }
        Review review = found.get();
        if (!review.isHidden()) {
            return ServiceResult.refused("Review " + review.getId() + " is not hidden.");
        }

        database.inTransaction(connection -> {
            review.setHidden(false);
            review.setHiddenReason(null);
            review.setHiddenAt(null);
            review.setHiddenBy(null);
            reviews.update(review);
            recalculateSellerRating(review.getSellerId());
        });

        String body = adminUsername + " restored a rating you are part of.";
        notifications.send(review.getSellerUsername(), "Rating restored", body,
                NotificationCategory.RATING, "review", review.getId());
        notifications.send(review.getBuyerUsername(), "Rating restored", body,
                NotificationCategory.RATING, "review", review.getId());
        return ServiceResult.ok();
    }

    /**
     * Stores the seller's one reply to a review and notifies the buyer who wrote it (BR-39).
     *
     * @param sellerUsername the signed-in seller
     * @param reviewId       the review to answer
     * @param reply          text from 1 to 1000 characters after trimming
     * @return success once the reply is stored, otherwise the first validation failure
     */
    public ServiceResult reply(String sellerUsername, String reviewId, String reply) {
        Optional<User> seller = requireSeller(sellerUsername);
        if (seller.isEmpty()) {
            return ServiceResult.refused("This action is only available to the signed-in seller.");
        }
        Optional<Review> found = reviews.findById(reviewId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no review with the id " + reviewId + ".");
        }
        Review review = found.get();
        if (!seller.get().getId().equals(review.getSellerId())) {
            return ServiceResult.refused("This review belongs to another seller.");
        }
        if (review.getSellerReply() != null && !review.getSellerReply().isBlank()) {
            return ServiceResult.refused("A reply has already been saved for this review.");
        }
        String trimmedReply = reply == null ? "" : reply.trim();
        if (trimmedReply.isEmpty()) {
            return ServiceResult.refused("A reply is required.");
        }
        if (trimmedReply.length() > MAX_SELLER_REPLY_LENGTH) {
            return ServiceResult.refused("A reply must be at most "
                    + MAX_SELLER_REPLY_LENGTH + " characters.");
        }
        review.setSellerReply(trimmedReply);
        reviews.update(review);
        notifications.send(review.getBuyerUsername(), "Seller replied to your review",
                "@" + seller.get().getUsername() + " replied to your review of '"
                        + review.getListingTitle() + "'.",
                NotificationCategory.RATING, "review", review.getId());
        return ServiceResult.ok();
    }

    /**
     * Stores one open seller flag for a visible review and notifies administrators (BR-39).
     *
     * @param sellerUsername the signed-in seller
     * @param reviewId       the review to flag
     * @param reason         why the review is inappropriate
     * @return success once the flag is stored, otherwise the first validation failure
     */
    public ServiceResult flag(String sellerUsername, String reviewId, String reason) {
        Optional<User> seller = requireSeller(sellerUsername);
        if (seller.isEmpty()) {
            return ServiceResult.refused("This action is only available to the signed-in seller.");
        }
        Optional<Review> found = reviews.findById(reviewId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no review with the id " + reviewId + ".");
        }
        Review review = found.get();
        if (!seller.get().getId().equals(review.getSellerId())) {
            return ServiceResult.refused("This review belongs to another seller.");
        }
        if (review.isHidden()) {
            return ServiceResult.refused("A hidden review cannot be flagged.");
        }
        if (review.isFlagged()) {
            return ServiceResult.refused("This review already has an open flag.");
        }
        Optional<String> reasonFailure = ReasonValidator.validate(reason);
        if (reasonFailure.isPresent()) {
            return ServiceResult.refused(reasonFailure.get());
        }
        review.setFlagged(true);
        review.setFlagReason(reason.trim());
        reviews.update(review);
        for (User admin : users.getUsersByRole(UserRole.ADMIN)) {
            notifications.send(admin.getUsername(), "Review flagged",
                    "@" + seller.get().getUsername() + " flagged @" + review.getBuyerUsername()
                            + "'s review of '" + review.getListingTitle() + "': "
                            + review.getFlagReason(),
                    NotificationCategory.MODERATION, "review", review.getId());
        }
        return ServiceResult.ok();
    }

    /**
     * Recalculates a seller's average from the reviews that are not hidden (1.2.13, BR-12, BR-28).
     *
     * <p>The average and the count live on the account rather than being computed on every read,
     * because the seller list of 3.3 shows both for every row. When every review is hidden the
     * count drops to zero, which is how a screen tells "not yet rated" apart from a genuine zero:
     * no review is worth zero stars, so the average of an empty set is stored as zero and read
     * together with the count.
     *
     * <p>Runs inside the caller's transaction when there is one, so a hiding and its recalculation
     * commit together.
     *
     * @param sellerId the account whose average is being recomputed, may be null
     */
    public void recalculateSellerRating(String sellerId) {
        if (sellerId == null) {
            return;
        }
        Optional<User> seller = users.findById(sellerId);
        if (seller.isEmpty()) {
            return;
        }
        List<Review> visible = reviews.getReviewsForSellerId(sellerId);
        double total = 0;
        for (Review review : visible) {
            total += review.getRating();
        }
        User account = seller.get();
        account.setRatingCount(visible.size());
        account.setAverageRating(visible.isEmpty() ? 0 : total / visible.size());
        users.update(account);
    }

    // --- reads ---------------------------------------------------------------------------------

    /** Every review, hidden ones included; the list of 3.8. */
    public List<Review> allReviews() {
        return reviews.getAllReviews();
    }

    /**
     * The reviews a seller's page shows: everything except the hidden ones.
     *
     * @param sellerId the seller's identifier
     */
    public List<Review> visibleForSeller(String sellerId) {
        return reviews.getReviewsForSellerId(sellerId);
    }

    /**
     * The reviews a seller received, hidden ones included (BR-28).
     *
     * @param sellerId the seller's identifier
     */
    public List<Review> receivedBySeller(String sellerId) {
        return reviews.getReviewsReceivedBySellerId(sellerId);
    }

    /**
     * The reviews one buyer wrote, hidden ones included (3.3.4).
     *
     * @param buyerId the buyer's identifier, not the username
     */
    public List<Review> writtenByBuyer(String buyerId) {
        return reviews.getReviewsWrittenByBuyerId(buyerId);
    }

    /* 3.5.5 The review a deal carries, for the record the All Deals screen opens. A read with no rule of
     * its own: hidden reviews are included (BR-28), and a null id is answered with an empty list by the
     * repository rather than by a check here. */
    public List<Review> forDeal(String dealId) {
        return reviews.getReviewsForDealId(dealId);
    }

    /**
     * The multi-condition filter of 3.8 (1.2.12); every argument is optional.
     *
     * @param sellerId the seller to keep, or null for any
     * @param buyerId  the buyer to keep, or null for any
     * @param rating   the exact star count, or null for any
     * @param from     earliest review date, inclusive; null for unbounded
     * @param to       latest review date, inclusive; null for unbounded
     */
    public List<Review> filtered(String sellerId, String buyerId, Integer rating,
                                 LocalDate from, LocalDate to) {
        return reviews.getReviewsFiltered(sellerId, buyerId, rating, from, to);
    }

    /**
     * Finds one review, hidden or not (1.2.10).
     *
     * @param reviewId the review, may be null
     * @return the review, or empty when there is none
     */
    public Optional<Review> find(String reviewId) {
        if (reviewId == null) {
            return Optional.empty();
        }
        return reviews.findById(reviewId);
    }

    private Optional<User> requireSeller(String username) {
        User session = SessionManager.getCurrentUser();
        if (username == null || session == null
                || !username.equalsIgnoreCase(session.getUsername())) {
            return Optional.empty();
        }
        Optional<User> found = users.findByUsername(username);
        if (found.isEmpty() || !found.get().isActive()
                || found.get().getRole() != UserRole.SELLER) {
            return Optional.empty();
        }
        return found;
    }
}
