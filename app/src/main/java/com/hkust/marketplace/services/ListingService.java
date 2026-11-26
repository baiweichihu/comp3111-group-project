package com.hkust.marketplace.services;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingReport;
import com.hkust.marketplace.models.ListingReportStatus;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.models.Offer;
import com.hkust.marketplace.models.OfferStatus;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.DealRepository;
import com.hkust.marketplace.repository.ListingRepository;
import com.hkust.marketplace.repository.OfferRepository;
import com.hkust.marketplace.repository.ReportRepository;
import com.hkust.marketplace.repository.UserRepository;
import com.hkust.marketplace.utils.AdminGuard;
import com.hkust.marketplace.utils.SessionManager;
import com.hkust.marketplace.validation.ListingValidator;
import com.hkust.marketplace.validation.ReasonValidator;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Listing rules for the admin portal and for the seller's submission form (9.5.5).
 *
 * <p>Four rules shape the class, and each of them reaches more than one table, which is why they
 * live here rather than in the repository:
 * <ul>
 *   <li><strong>A submission is approved or rejected as a whole</strong> (BR-20, BR-19). Both
 *       actions apply only to a listing in Pending Review, and a rejection needs a written reason
 *       that is stored and shown to the seller.</li>
 *   <li><strong>A takedown has consequences</strong> (BR-23, BR-29). The listing becomes Removed,
 *       its open offers become Declined, its InProgress deals become Cancelled, every open report
 *       about it becomes Actioned, and the seller and the affected buyers are told. All of that
 *       happens in one transaction, so a failure part way leaves the listing as it was.</li>
 *   <li><strong>A permanent deletion needs a clean history</strong> (BR-24). No Accepted offer, no
 *       deal and no waiting offer may exist; when one does, the takedown is the only removal
 *       available and the refusal says which record stands in the way.</li>
 *   <li><strong>An administrator may write a listing</strong> (BR-21, BR-22). Both the edit and the
 *       entry created on a seller's behalf are held to the seller's form rules, the entry goes live
 *       at once, and the seller is told either way.</li>
 * </ul>
 *
 * <p>No JavaFX type appears here (9.5.10); the screens read {@link ServiceResult} and print it.
 */
public final class ListingService {

    private final Database database;
    private final ListingRepository listings;
    private final OfferRepository offers;
    private final DealRepository deals;
    private final ReportRepository reports;
    private final UserRepository users;
    private final NotificationService notifications;

    /**
     * @param database      the open database, used for the transactions of this service
     * @param listings      listings and their photos
     * @param offers        offers, closed by a takedown
     * @param deals         deals, cancelled by a takedown
     * @param reports       reports, actioned by a takedown
     * @param users         accounts, read to notify the seller and the administrators
     * @param notifications the board the decisions are announced on
     */
    public ListingService(Database database, ListingRepository listings, OfferRepository offers,
                          DealRepository deals, ReportRepository reports, UserRepository users,
                          NotificationService notifications) {
        this.database = database;
        this.listings = listings;
        this.offers = offers;
        this.deals = deals;
        this.reports = reports;
        this.users = users;
        this.notifications = notifications;
    }

    // --- seller submission ---------------------------------------------------------------------

    /**
     * Stores a seller's submission and puts it in the review queue.
     *
     * <p>The listing starts as Pending Review and the administrators are told, which is what makes
     * the queue of 3.2 non-empty. The field rules are the same ones the admin edit uses, so a
     * listing cannot become reviewable by one route and not by the other.
     *
     * @param draft the values the seller's form holds; its seller id and username must be set
     * @return {@link ServiceResult#ok()} once the listing is queued, otherwise every failed field
     */
    public ServiceResult submitForReview(Listing draft) {
        return submitForReview(draft, List.of());
    }

    /**
     * Stores a seller's submission, its photos and the administrator notifications together.
     *
     * @param draft the values the seller's form holds; its seller id and username must be set
     * @param selectedPhotos image files selected by the seller, up to {@link PhotoStore#MAX_PHOTOS}
     * @return {@link ServiceResult#ok()} once the listing is queued, otherwise the field or photo
     *         failure
     */
    public ServiceResult submitForReview(Listing draft, List<File> selectedPhotos) {
        List<File> photos = List.copyOf(Objects.requireNonNull(selectedPhotos, "selectedPhotos"));
        if (photos.size() > PhotoStore.MAX_PHOTOS) {
            return ServiceResult.refused("A listing can have up to " + PhotoStore.MAX_PHOTOS + " photos.");
        }
        List<String> failures = ListingValidator.validate(draft);
        if (!failures.isEmpty()) {
            return ServiceResult.refused(failures);
        }
        /* The seller's form knows the username from the session but not the identifier; the row
         * needs both, and the identifier is what every read of "my listings" uses (9.3.12). */
        if (draft.getSellerId() == null) {
            Optional<User> seller = draft.getSellerUsername() == null
                    ? Optional.empty()
                    : users.findByUsername(draft.getSellerUsername());
            if (seller.isEmpty()) {
                return ServiceResult.refused(
                        "There is no account with the username " + draft.getSellerUsername() + ".");
            }
            draft.setSellerId(seller.get().getId());
            draft.setSellerFullName(seller.get().getFullName());
        }
        draft.setStatus(ListingStatus.PENDING_REVIEW);
        draft.setPostedAt(LocalDateTime.now());
        try {
            database.inTransaction(connection -> {
                listings.insert(draft);
                if (!photos.isEmpty()) {
                    List<String> photoPaths = new ArrayList<>();
                    for (int position = 0; position < photos.size(); position++) {
                        photoPaths.add(PhotoStore.save(photos.get(position), draft.getId(), position));
                    }
                    draft.setPhotoPaths(photoPaths);
                    listings.update(draft);
                }
                for (User admin : users.getUsersByRole(UserRole.ADMIN)) {
                    notifications.send(admin.getUsername(), "New listing submitted",
                            draft.getSellerUsername() + " submitted '" + draft.getTitle() + "' for review.",
                            NotificationCategory.SUBMISSION, "listing", draft.getId());
                }
            });
        } catch (PhotoStoreException rejectedPhoto) {
            PhotoStore.deleteAll(draft.getId());
            return ServiceResult.refused(rejectedPhoto.getMessage());
        } catch (RuntimeException failedSubmission) {
            if (!photos.isEmpty() && draft.getId() != null) {
                try {
                    PhotoStore.deleteAll(draft.getId());
                } catch (PhotoStoreException cleanupFailure) {
                    failedSubmission.addSuppressed(cleanupFailure);
                }
            }
            throw failedSubmission;
        }
        return ServiceResult.ok();
    }

    // --- review --------------------------------------------------------------------------------

    /* 2.2.1 The seven writes below are administrator actions, and each runs the guard before it
     * reads anything: the refusals that name a state, a title or a blocking record would otherwise
     * let a caller read the database. The seller's own two writes (submitForReview,
     * withdrawBySeller) judge the caller instead. */
    /**
     * Approves a pending submission (UC-A1 step 4.1, BR-20).
     *
     * <p>The listing goes live and records which administrator approved it and when, so the seller
     * can see who decided. A rejection reason left from an earlier round is cleared, because an
     * approval is not a rejection that has to be explained.
     *
     * <p>A submission whose seller has been deactivated is refused: nothing may go live on behalf of
     * an account that can no longer sign in. A rejection of the same submission stays available,
     * because a rejected entry is not on the marketplace either and the seller still has to be told
     * why. The check is here rather than in the screen so that every caller gets the same answer.
     *
     * @param listingId     the listing, may be null
     * @param adminUsername the administrator deciding
     * @return {@link ServiceResult#ok()} once the listing is live
     */
    public ServiceResult approve(String listingId, String adminUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<Listing> found = listings.findById(listingId);
        if (found.isEmpty()) {
            return ServiceResult.refused(noSuchListing(listingId));
        }
        Listing listing = found.get();
        if (listing.getStatus() != ListingStatus.PENDING_REVIEW) {
            return ServiceResult.refused(refusalOfState(listing, "approved"));
        }
        /* 3.2.7 / A3 A deactivated account cannot have its submission approved, and its rejection
         * stays available. The account is read by id, not by username: after a permanent deletion the
         * name may already belong to a different account (BR-27). */
        Optional<User> seller = listing.getSellerId() == null
                ? Optional.empty()
                : users.findById(listing.getSellerId());
        if (seller.isPresent() && !seller.get().isActive()) {
            return ServiceResult.refused(seller.get().getUsername()
                    + " is deactivated, so this submission cannot be approved.");
        }
        listing.setStatus(ListingStatus.LIVE);
        listing.setReviewedAt(LocalDateTime.now());
        listing.setReviewedBy(adminUsername);
        listing.setRejectionReason(null);
        listings.update(listing);
        notifications.send(listing.getSellerUsername(), "Listing approved",
                "'" + listing.getTitle() + "' is live and can be seen by buyers.",
                NotificationCategory.LISTING, "listing", listing.getId());
        return ServiceResult.ok();
    }

    /**
     * Rejects a pending submission (UC-A1 step 4.2, BR-19, BR-20).
     *
     * <p>The reason is required and is stored with the listing, because it is the sentence the
     * seller reads. The listing keeps the text of the rejection and its reviewer; a later approval
     * clears the text.
     *
     * @param listingId     the listing, may be null
     * @param adminUsername the administrator deciding
     * @param reason        why the submission was refused, may be null
     * @return {@link ServiceResult#ok()} once the listing is rejected
     */
    public ServiceResult reject(String listingId, String adminUsername, String reason) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<Listing> found = listings.findById(listingId);
        if (found.isEmpty()) {
            return ServiceResult.refused(noSuchListing(listingId));
        }
        Listing listing = found.get();
        if (listing.getStatus() != ListingStatus.PENDING_REVIEW) {
            return ServiceResult.refused(refusalOfState(listing, "rejected"));
        }
        Optional<String> reasonFailure = ReasonValidator.validate(reason);
        if (reasonFailure.isPresent()) {
            return ServiceResult.refused(reasonFailure.get());
        }
        listing.setStatus(ListingStatus.REJECTED);
        listing.setRejectionReason(reason.trim());
        listing.setReviewedAt(LocalDateTime.now());
        listing.setReviewedBy(adminUsername);
        listings.update(listing);
        notifications.send(listing.getSellerUsername(), "Listing rejected",
                "'" + listing.getTitle() + "' was rejected: " + reason.trim(),
                NotificationCategory.LISTING, "listing", listing.getId());
        return ServiceResult.ok();
    }

    // --- admin writes a listing ----------------------------------------------------------------

    /**
     * Stores a listing an administrator wrote on a seller's behalf (3.7, BR-22).
     *
     * <p>The entry goes live at once: the administrator is the approver, and reviewing one's own
     * entry would mean deciding twice. The row records that an administrator created it, so the
     * seller can see that the authorship is not their own, and the seller is told.
     *
     * <p>The chosen account must be an active seller; a buyer, an administrator or a deactivated
     * seller is refused before anything is written.
     *
     * @param sellerUsername the account the listing is stored under, may be null
     * @param draft          the values the form holds
     * @param adminUsername  the administrator creating it
     * @return {@link ServiceResult#ok()} once the listing is live, otherwise every failed field
     */
    public ServiceResult createOnBehalf(String sellerUsername, Listing draft, String adminUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<User> seller = sellerUsername == null
                ? Optional.empty()
                : users.findByUsername(sellerUsername);
        if (seller.isEmpty()) {
            return ServiceResult.refused("There is no account with the username " + sellerUsername + ".");
        }
        if (seller.get().getRole() != UserRole.SELLER) {
            return ServiceResult.refused(seller.get().getUsername() + " is not a seller.");
        }
        if (!seller.get().isActive()) {
            return ServiceResult.refused(seller.get().getUsername() + " is deactivated.");
        }
        List<String> failures = ListingValidator.validate(draft);
        if (!failures.isEmpty()) {
            return ServiceResult.refused(failures);
        }

        draft.setSellerId(seller.get().getId());
        draft.setSellerUsername(seller.get().getUsername());
        draft.setSellerFullName(seller.get().getFullName());
        draft.setCreatedByAdmin(true);
        draft.setCreatedBy(adminUsername);
        draft.setStatus(ListingStatus.LIVE);
        draft.setPostedAt(LocalDateTime.now());
        /* The administrator is the approver of the entry they wrote (BR-22), so the reviewer fields
         * are filled in as well; a screen that shows who approved a listing stays truthful. */
        draft.setReviewedAt(LocalDateTime.now());
        draft.setReviewedBy(adminUsername);
        listings.insert(draft);
        notifications.send(draft.getSellerUsername(), "Listing added for you",
                adminUsername + " added '" + draft.getTitle() + "' to your listings.",
                NotificationCategory.LISTING, "listing", draft.getId());
        return ServiceResult.ok();
    }

    /**
     * Writes back an edited listing (3.7, BR-21).
     *
     * <p>The same field rules apply as for the seller's form, and the status is not touched: an
     * edit changes what the listing says, not where it is in its life.
     *
     * <p>The seller is told which fields changed, because the listing is theirs and the notice is
     * the only record they get of an administrator having touched it. The fields are compared with
     * the stored row rather than taken from the form, so a value that was retyped to the same text
     * is not reported as a change. The status never appears in that list, because an edit cannot
     * change it.
     *
     * @param edited        the listing carrying the new field values; its id must be set
     * @param adminUsername the administrator editing it
     * @return {@link ServiceResult#ok()} once the listing is written back
     */
    public ServiceResult saveEdits(Listing edited, String adminUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        if (edited == null || edited.getId() == null) {
            return ServiceResult.refused("Choose a listing to edit.");
        }
        Optional<Listing> stored = listings.findById(edited.getId());
        if (stored.isEmpty()) {
            return ServiceResult.refused(noSuchListing(edited.getId()));
        }
        List<String> failures = ListingValidator.validate(edited);
        if (!failures.isEmpty()) {
            return ServiceResult.refused(failures);
        }
        List<String> changed = changedFields(stored.get(), edited);
        edited.setStatus(stored.get().getStatus());
        listings.update(edited);
        notifications.send(edited.getSellerUsername(), "Listing updated",
                adminUsername + " updated '" + edited.getTitle() + "': "
                        + (changed.isEmpty() ? "no field changed" : String.join(", ", changed)) + ".",
                NotificationCategory.LISTING, "listing", edited.getId());
        return ServiceResult.ok();
    }

    /**
     * Saves changes made by the seller who owns a listing (BR-31, BR-34, BR-35).
     *
     * <p>Listings in Reserved, Sold, Lent or Given status cannot be edited. A rejected listing is
     * returned to Pending Review and sent to the administrators again; other statuses stay as they
     * were. Pending or countered offers require explicit confirmation before their buyers are told
     * which fields changed.
     *
     * @param edited the proposed listing fields, including its identifier
     * @param sellerUsername the signed-in seller
     * @param confirmedOpenOffers whether the seller confirmed notifying buyers with open offers
     * @return success once the listing is saved, otherwise the first refusal or validation failure
     */
    public ServiceResult saveSellerEdits(Listing edited, String sellerUsername,
                                         boolean confirmedOpenOffers) {
        User signedIn = SessionManager.getCurrentUser();
        if (signedIn == null) {
            return ServiceResult.refused("Sign in as a seller to edit a listing.");
        }
        if (!SessionManager.refresh(users::findByUsername)) {
            return ServiceResult.refused(AdminGuard.SESSION_ENDED);
        }
        signedIn = SessionManager.getCurrentUser();
        if (signedIn.getRole() != UserRole.SELLER
                || sellerUsername == null
                || !sellerUsername.equalsIgnoreCase(signedIn.getUsername())) {
            return ServiceResult.refused("Sign in as the seller who owns this listing.");
        }
        if (edited == null || edited.getId() == null) {
            return ServiceResult.refused("Choose a listing to edit.");
        }
        Optional<Listing> stored = listings.findById(edited.getId());
        if (stored.isEmpty()) {
            return ServiceResult.refused(noSuchListing(edited.getId()));
        }
        Listing current = stored.get();
        if (!signedIn.getUsername().equalsIgnoreCase(current.getSellerUsername())) {
            return ServiceResult.refused("This listing belongs to another account.");
        }
        if (current.getStatus() == ListingStatus.RESERVED
                || current.getStatus() == ListingStatus.SOLD
                || current.getStatus() == ListingStatus.LENT
                || current.getStatus() == ListingStatus.GIVEN) {
            return ServiceResult.refused(refusalOfState(current, "edited"));
        }

        edited.setPhotoPaths(current.getPhotoPaths());
        List<String> failures = ListingValidator.validate(edited);
        if (!failures.isEmpty()) {
            return ServiceResult.refused(failures);
        }
        List<String> changed = changedFields(current, edited);
        if (changed.isEmpty()) {
            return ServiceResult.refused("There are no listing changes to save.");
        }

        List<Offer> openOffers = offers.getOpenOffersForListing(current.getId());
        if (!openOffers.isEmpty() && !confirmedOpenOffers) {
            return ServiceResult.refused(
                    "This listing has open offers. Confirm that the affected buyers will be notified.");
        }

        ListingStatus previousStatus = current.getStatus();
        edited.setStatus(previousStatus == ListingStatus.REJECTED
                ? ListingStatus.PENDING_REVIEW : previousStatus);
        edited.setSellerId(current.getSellerId());
        edited.setSellerUsername(current.getSellerUsername());
        edited.setSellerFullName(current.getSellerFullName());
        edited.setPostedAt(current.getPostedAt());
        edited.setReviewedAt(current.getReviewedAt());
        edited.setReviewedBy(current.getReviewedBy());
        edited.setRejectionReason(current.getRejectionReason());
        edited.setRemovedReason(current.getRemovedReason());
        edited.setRemovedAt(current.getRemovedAt());
        edited.setRemovedBy(current.getRemovedBy());
        edited.setCreatedByAdmin(current.isCreatedByAdmin());
        edited.setCreatedBy(current.getCreatedBy());
        edited.setViewCount(current.getViewCount());
        listings.update(edited);

        if (previousStatus == ListingStatus.REJECTED) {
            for (User admin : users.getUsersByRole(UserRole.ADMIN)) {
                notifications.send(admin.getUsername(), "New listing submitted",
                        edited.getSellerUsername() + " resubmitted '" + edited.getTitle()
                                + "' for review.",
                        NotificationCategory.SUBMISSION, "listing", edited.getId());
            }
        }
        if (!openOffers.isEmpty()) {
            Set<String> buyersToNotify = new LinkedHashSet<>();
            for (Offer offer : openOffers) {
                if (offer.getBuyerUsername() != null) {
                    buyersToNotify.add(offer.getBuyerUsername());
                }
            }
            String message = "The seller updated '" + edited.getTitle() + "': "
                    + String.join(", ", changed) + ".";
            for (String buyer : buyersToNotify) {
                notifications.send(buyer, "Listing updated", message,
                        NotificationCategory.OFFER, "listing", edited.getId());
            }
        }
        return ServiceResult.ok();
    }

    /* BR-21 The notice names what changed. The wording is the one the form uses for the field, in
     * form order, so the seller can find it on their own screen; price and lending duration are
     * compared as values rather than as text, and the status is not compared at all. */
    private static List<String> changedFields(Listing stored, Listing edited) {
        List<String> changed = new ArrayList<>();
        if (!Objects.equals(stored.getTitle(), edited.getTitle())) {
            changed.add("item name");
        }
        if (!Objects.equals(stored.getDescription(), edited.getDescription())) {
            changed.add("description");
        }
        if (!Objects.equals(stored.getCategory(), edited.getCategory())) {
            changed.add("category");
        }
        if (!Objects.equals(stored.getCondition(), edited.getCondition())) {
            changed.add("condition");
        }
        if (stored.getType() != edited.getType()) {
            changed.add("type");
        }
        if (!Objects.equals(stored.getPrice(), edited.getPrice())) {
            changed.add("price");
        }
        if (!Objects.equals(stored.getLendingDays(), edited.getLendingDays())) {
            changed.add("lending duration");
        }
        if (!Objects.equals(stored.getMeetupLocation(), edited.getMeetupLocation())) {
            changed.add("meet-up location");
        }
        if (!Objects.equals(stored.getPhotoPaths(), edited.getPhotoPaths())) {
            changed.add("photos");
        }
        return changed;
    }

    // --- takedown ------------------------------------------------------------------------------

    /**
     * Takes a live listing down and settles everything that depended on it (BR-23, BR-29).
     *
     * <p>In one transaction the listing becomes Removed with its reason, its Pending and Countered
     * offers become Declined, its InProgress deals become Cancelled, and every open report about it
     * becomes Actioned. The seller and every buyer with an active interest are then told; a review
     * that already exists is left alone, because it belongs to a finished deal.
     *
     * <p>The transaction is what makes the outcome all-or-nothing: a listing marked Removed while
     * one of its offers still waits on somebody would leave a buyer holding an offer on an item
     * that cannot be sold.
     *
     * @param listingId     the listing, may be null
     * @param reason        why it was taken down, may be null
     * @param adminUsername the administrator deciding
     * @return {@link ServiceResult#ok()} once every write is committed
     */
    public ServiceResult takeDown(String listingId, String reason, String adminUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<Listing> found = listings.findById(listingId);
        if (found.isEmpty()) {
            return ServiceResult.refused(noSuchListing(listingId));
        }
        Listing listing = found.get();
        if (!canBeTakenDown(listing.getStatus())) {
            return ServiceResult.refused(refusalOfState(listing, "taken down"));
        }
        Optional<String> reasonFailure = ReasonValidator.validate(reason);
        if (reasonFailure.isPresent()) {
            return ServiceResult.refused(reasonFailure.get());
        }

        String trimmedReason = reason.trim();
        List<Offer> openOffers = offers.getOpenOffersForListing(listing.getId());
        List<Deal> runningDeals = new ArrayList<>();
        for (Deal deal : deals.getDealsForListingId(listing.getId())) {
            if (deal.getStatus() == DealStatus.IN_PROGRESS) {
                runningDeals.add(deal);
            }
        }
        List<ListingReport> openReports = new ArrayList<>();
        for (ListingReport report : reports.getReportsForListing(listing.getId())) {
            if (report.getStatus() == ListingReportStatus.OPEN) {
                openReports.add(report);
            }
        }

        database.inTransaction(connection -> {
            listing.setStatus(ListingStatus.REMOVED);
            listing.setRemovedReason(trimmedReason);
            listing.setRemovedAt(LocalDateTime.now());
            listing.setRemovedBy(adminUsername);
            listings.update(listing);

            for (Offer offer : openOffers) {
                offer.setStatus(OfferStatus.DECLINED);
                offers.update(offer);
            }
            for (Deal deal : runningDeals) {
                deal.setStatus(DealStatus.CANCELLED);
                deals.update(deal);
            }
            for (ListingReport report : openReports) {
                report.setStatus(ListingReportStatus.ACTIONED);
                report.setHandledAt(LocalDateTime.now());
                report.setHandledBy(adminUsername);
                reports.update(report);
            }
        });

        notifyTakedown(listing, trimmedReason, openOffers, runningDeals, openReports);
        return ServiceResult.ok();
    }

    /**
     * Takes a reported listing down, starting from the report (3.9, BR-29).
     *
     * <p>The report itself is closed by {@link #takeDown(String, String, String)}, which actions
     * every open report about that listing in the same step. Refused when the report has already
     * been decided, which is what BR-20 asks for.
     *
     * @param reportId      the report being acted on, may be null
     * @param reason        why the listing was taken down, may be null
     * @param adminUsername the administrator deciding
     * @return {@link ServiceResult#ok()} once the listing and the reports are settled
     */
    public ServiceResult takeDownReported(String reportId, String reason, String adminUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<ListingReport> found = reports.findById(reportId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no report with the id " + reportId + ".");
        }
        ListingReport report = found.get();
        if (report.getStatus() != ListingReportStatus.OPEN) {
            return ServiceResult.refused("Report " + report.getId() + " is "
                    + report.getStatus().getLabel() + ".");
        }
        return takeDown(report.getListingId(), reason, adminUsername);
    }

    // --- permanent deletion --------------------------------------------------------------------

    /**
     * Names every record that blocks a permanent deletion (BR-24).
     *
     * <p>A listing may be deleted only when it carries no trading history and nobody is waiting on
     * it: no Accepted offer, no deal of any state, and no Pending or Countered offer.
     *
     * @param listingId the listing, may be null
     * @return one readable sentence per blocking record; empty when the deletion may go ahead
     */
    public List<String> deletionBlockers(String listingId) {
        List<String> blockers = new ArrayList<>();
        Optional<Listing> found = listings.findById(listingId);
        if (found.isEmpty()) {
            return blockers;
        }
        for (Offer offer : offers.getOffersForListing(found.get().getId())) {
            OfferStatus status = offer.getStatus();
            if (status == OfferStatus.ACCEPTED || status.isOpen()) {
                blockers.add("Offer " + offer.getId() + " is " + status.getLabel() + ".");
            }
        }
        for (Deal deal : deals.getDealsForListingId(found.get().getId())) {
            blockers.add("Deal " + deal.getId() + " (" + deal.getStatus().getLabel()
                    + ") was struck on this listing.");
        }
        return blockers;
    }

    /**
     * What the screen says when a permanent deletion is blocked (3.7 BR-24).
     *
     * <p>{@link #deletionBlockers(String)} names the records; this adds the advice that goes under
     * them, so the wording of a refusal is decided beside the rule that produced it.
     *
     * @param listingId the listing, may be null
     * @return the paragraph to show, or empty when nothing blocks the deletion
     */
    public Optional<String> deletionRefusal(String listingId) {
        List<String> blockers = deletionBlockers(listingId);
        if (blockers.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(String.join("\n", blockers)
                + "\n\nTake the listing down instead: the trading record has to be kept.");
    }

    /**
     * Deletes a listing and its photos for good (BR-24).
     *
     * <p>Refused while {@link #deletionBlockers(String)} is not empty; in that case the takedown of
     * BR-23 is the only removal available. The administrator types the title to confirm, which is
     * passed in here so the check is testable without a dialog. The seller is told afterwards.
     *
     * @param listingId      the listing, may be null
     * @param confirmedTitle the title the administrator typed, as typed
     * @param adminUsername  the administrator deleting it
     * @return {@link ServiceResult#ok()} once the listing and its photos are gone
     */
    public ServiceResult deletePermanently(String listingId, String confirmedTitle,
                                           String adminUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<Listing> found = listings.findById(listingId);
        if (found.isEmpty()) {
            return ServiceResult.refused(noSuchListing(listingId));
        }
        Listing listing = found.get();
        List<String> blockers = deletionBlockers(listing.getId());
        if (!blockers.isEmpty()) {
            return ServiceResult.refused(blockers);
        }
        if (confirmedTitle == null || !confirmedTitle.equals(listing.getTitle())) {
            return ServiceResult.refused("Type the listing title exactly to confirm the deletion.");
        }

        database.inTransaction(connection -> listings.removeById(listing.getId()));
        /* 9.11.7 The rows go with the transaction above; the image files go after it commits. The
         * file system has no rollback, so removing the files first would leave a rolled-back row
         * pointing at pictures that no longer exist. A file that cannot be removed now only leaves
         * an orphan directory, which PhotoStore.deleteOrphans() drops at the next start. */
        try {
            PhotoStore.deleteAll(listing.getId());
        } catch (PhotoStoreException leftover) {
            /* The listing is already gone; a stale picture is the smaller of the two problems. */
        }
        notifications.send(listing.getSellerUsername(), "Listing deleted",
                adminUsername + " deleted '" + listing.getTitle() + "' permanently.",
                NotificationCategory.LISTING);
        return ServiceResult.ok();
    }

    /**
     * Deletes a seller's own listing.
     *
     * <p>This is the seller removing something they posted, not the administrator's takedown: no
     * reason is asked for and no buyer is told, because the listing leaves the marketplace the same
     * way it would if it had never been posted. The same guard applies as for any permanent deletion
     * (BR-24) — a listing that carries an accepted offer, a deal, or an offer still waiting cannot
     * be removed, and the refusal names the record that blocks it.
     *
     * @param listingId      the listing, may be null
     * @param sellerUsername the seller asking; must own the listing
     * @return {@link ServiceResult#ok()} once the listing and its photos are gone
     */
    public ServiceResult withdrawBySeller(String listingId, String sellerUsername) {
        Optional<Listing> found = listings.findById(listingId);
        if (found.isEmpty()) {
            return ServiceResult.refused(noSuchListing(listingId));
        }
        Listing listing = found.get();
        if (sellerUsername == null || !sellerUsername.equalsIgnoreCase(listing.getSellerUsername())) {
            return ServiceResult.refused("This listing belongs to another account.");
        }
        List<String> blockers = deletionBlockers(listing.getId());
        if (!blockers.isEmpty()) {
            return ServiceResult.refused(blockers);
        }
        database.inTransaction(connection -> listings.removeById(listing.getId()));
        return ServiceResult.ok();
    }

    // --- reads ---------------------------------------------------------------------------------

    /** Every listing in every status; the page of 3.7. */
    public List<Listing> allListings() {
        return listings.getAllListings();
    }

    /** The listings waiting for review; the queue of 3.2. */
    public List<Listing> pendingListings() {
        return listings.getPendingListings();
    }

    /** The listings a buyer may see. */
    public List<Listing> liveListings() {
        return listings.getLiveListings();
    }

    /**
     * The multi-condition filter of 3.7 (1.2.5); every argument is optional.
     *
     * @param status   the status to keep, or null for any
     * @param type     the type to keep, or null for any
     * @param category the category to keep, or null for any
     * @param sellerId the owner to keep, or null for any
     * @param keyword  text that must appear in the title or description, or null for any
     */
    public List<Listing> filtered(ListingStatus status, ListingType type, String category,
                                  String sellerId, String keyword) {
        return listings.getListingsFiltered(status, type, category, sellerId, keyword);
    }

    /**
     * The listings one account owns, in any status (3.3.2, 3.3.4).
     *
     * @param sellerId the identifier of the owning account, not its username
     */
    public List<Listing> listingsOf(String sellerId) {
        return listings.getListingsBySellerId(sellerId);
    }

    /**
     * How many listings one account owns in one status; the count the review card prints (3.2.3).
     *
     * @param sellerId the identifier of the owning account
     * @param status   the status to count; null counts every status
     */
    public long countBySeller(String sellerId, ListingStatus status) {
        return listings.countListingsBySellerId(sellerId, status);
    }

    /**
     * Finds one listing with its photos.
     *
     * @param listingId the listing, may be null
     * @return the listing, or empty when there is none
     */
    public Optional<Listing> find(String listingId) {
        if (listingId == null) {
            return Optional.empty();
        }
        return listings.findById(listingId);
    }

    /* 3.7.4 The details dialog lists the offers behind a listing. The repository stays inside this
     * class, so the controller gains a service method rather than another repository to wire. */
    /**
     * The offers made on one listing, in any state (3.7.4).
     *
     * @param listingId the listing, may be null
     * @return a new list on every call; empty when the id is null
     */
    public List<Offer> offersFor(String listingId) {
        if (listingId == null) {
            return List.of();
        }
        return offers.getOffersForListing(listingId);
    }

    /**
     * Adds one to the view counter of a listing (1.2.9).
     *
     * @param listingId the listing, may be null
     */
    public void incrementViewCount(String listingId) {
        if (listingId != null) {
            listings.incrementViewCount(listingId);
        }
    }

    // --- helpers -------------------------------------------------------------------------------

    /* 3.7.5 BR-20: the page greys the Remove button with this same test, so the statuses a takedown
     * applies to are stated once. Sold, Given, Rejected and Removed are already settled; Pending
     * Review has never been live. */
    public static boolean canBeTakenDown(ListingStatus status) {
        return status == ListingStatus.LIVE || status == ListingStatus.RESERVED
                || status == ListingStatus.LENT;
    }

    private static String refusalOfState(Listing listing, String action) {
        return "Listing " + listing.getId() + " is " + listing.getStatus().getLabel()
                + ", so it cannot be " + action + ".";
    }

    private static String noSuchListing(String listingId) {
        return "There is no listing with the id " + listingId + ".";
    }

    /*
     * BR-23 names the recipients of a takedown: the seller, and every buyer holding an open offer or
     * a running deal. BR-29 adds the buyers whose open report was actioned. The set is collected by
     * account so that a buyer with two offers on the same listing is told once.
     */
    private void notifyTakedown(Listing listing, String reason, List<Offer> openOffers,
                                List<Deal> runningDeals, List<ListingReport> openReports) {
        notifications.send(listing.getSellerUsername(), "Listing removed",
                "'" + listing.getTitle() + "' was removed: " + reason,
                NotificationCategory.LISTING, "listing", listing.getId());

        Set<String> buyers = new LinkedHashSet<>();
        for (Offer offer : openOffers) {
            if (offer.getBuyerUsername() != null) {
                buyers.add(offer.getBuyerUsername());
            }
        }
        for (Deal deal : runningDeals) {
            if (deal.getBuyerUsername() != null) {
                buyers.add(deal.getBuyerUsername());
            }
        }
        for (ListingReport report : openReports) {
            if (report.getBuyerUsername() != null) {
                buyers.add(report.getBuyerUsername());
            }
        }
        for (String buyer : buyers) {
            notifications.send(buyer, "Listing removed",
                    "'" + listing.getTitle() + "' is no longer available: " + reason,
                    NotificationCategory.LISTING, "listing", listing.getId());
        }
    }
}
