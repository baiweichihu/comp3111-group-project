package com.hkust.marketplace.services;

import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingReport;
import com.hkust.marketplace.models.ListingReportStatus;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.ListingRepository;
import com.hkust.marketplace.repository.ReportRepository;
import com.hkust.marketplace.repository.UserRepository;
import com.hkust.marketplace.utils.AdminGuard;
import com.hkust.marketplace.validation.ReasonValidator;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Report rules: a buyer complains, an administrator decides (9.5.8, Task 3.9, BR-29).
 *
 * <p>A report is never deleted. Dismissing it leaves the listing untouched and records who decided;
 * taking the reported listing down actions the report as part of the takedown, which is why that
 * path runs through {@link ListingService} rather than writing the listing here — BR-29 says a
 * decision on a report closes every other open report on the same listing in the same step, and
 * only the takedown knows how to do that.
 *
 * <p>BR-13 lets one buyer hold one open report per listing. The check runs before the insert so
 * that the buyer reads a sentence instead of a constraint error; the partial unique index of 9.3.9
 * holds when two submissions arrive at once.
 *
 * <p>No JavaFX type appears here (9.5.10).
 */
public final class ReportService {

    private final ReportRepository reports;
    private final ListingRepository listings;
    private final UserRepository users;
    private final ListingService listingService;
    private final NotificationService notifications;

    /**
     * @param reports        the queue
     * @param listings       listings, read to copy their facts onto a report and to refuse a
     *                       removed one
     * @param users          accounts, read to notify the administrators and the reporting buyer
     * @param listingService the takedown a reported listing receives
     * @param notifications  the board the decisions are announced on
     */
    public ReportService(ReportRepository reports, ListingRepository listings, UserRepository users,
                         ListingService listingService, NotificationService notifications) {
        this.reports = reports;
        this.listings = listings;
        this.users = users;
        this.listingService = listingService;
        this.notifications = notifications;
    }

    /**
     * Files a buyer's report about a listing (UC-B1 step 3, BR-13).
     *
     * <p>The listing title and the seller are copied onto the report, so the queue still shows what
     * the complaint was about after the listing itself is removed. The report changes nothing about
     * the listing, and the administrators receive a moderation notification.
     *
     * @param buyerUsername the account filing it, may be null
     * @param listingId     the listing complained about, may be null
     * @param reason        what is wrong with it, may be null
     * @return {@link ServiceResult#ok()} once the report is queued
     */
    public ServiceResult report(String buyerUsername, String listingId, String reason) {
        Optional<User> buyer = buyerUsername == null
                ? Optional.empty()
                : users.findByUsername(buyerUsername);
        if (buyer.isEmpty()) {
            return ServiceResult.refused("There is no account with the username " + buyerUsername + ".");
        }
        Optional<Listing> found = listings.findById(listingId);
        if (found.isEmpty()) {
            return ServiceResult.refused("There is no listing with the id " + listingId + ".");
        }
        Listing listing = found.get();
        if (listing.getStatus() == ListingStatus.REMOVED) {
            return ServiceResult.refused("This listing has already been removed.");
        }
        Optional<String> reasonFailure = ReasonValidator.validate(reason);
        if (reasonFailure.isPresent()) {
            return ServiceResult.refused(reasonFailure.get());
        }
        if (reports.hasOpenReport(buyer.get().getId(), listing.getId())) {
            return ServiceResult.refused("You already have an open report about this listing.");
        }

        ListingReport report = new ListingReport();
        report.setListingId(listing.getId());
        report.setListingTitle(listing.getTitle());
        report.setSellerId(listing.getSellerId());
        report.setSellerUsername(listing.getSellerUsername());
        report.setBuyerId(buyer.get().getId());
        report.setBuyerUsername(buyer.get().getUsername());
        report.setReason(reason.trim());
        report.setStatus(ListingReportStatus.OPEN);
        reports.insert(report);

        for (User admin : users.getUsersByRole(UserRole.ADMIN)) {
            notifications.send(admin.getUsername(), "New report",
                    buyer.get().getUsername() + " reported '" + listing.getTitle() + "'.",
                    NotificationCategory.MODERATION, "report", report.getId());
        }
        return ServiceResult.ok();
    }

    /* 2.2.1 Dismissing and taking down are administrator actions: the guard runs before the report
     * is read. Filing one (report) belongs to the buyer and judges the caller instead. */
    /**
     * Dismisses a report, leaving the listing as it is (3.9, BR-20, BR-29).
     *
     * <p>No reason is required, and the listing is not touched. The buyer who filed the report is
     * told the outcome.
     *
     * @param reportId      the report, may be null
     * @param adminUsername the administrator deciding
     * @return {@link ServiceResult#ok()} once the report is dismissed
     */
    public ServiceResult dismiss(String reportId, String adminUsername) {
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
        report.setStatus(ListingReportStatus.DISMISSED);
        report.setHandledAt(LocalDateTime.now());
        report.setHandledBy(adminUsername);
        reports.update(report);
        notifications.send(report.getBuyerUsername(), "Report dismissed",
                "Your report about '" + report.getListingTitle() + "' was reviewed and dismissed.",
                NotificationCategory.MODERATION, "report", report.getId());
        return ServiceResult.ok();
    }

    /**
     * Takes the reported listing down, which actions this report and every other open one on it
     * (3.9, BR-29).
     *
     * @param reportId      the report, may be null
     * @param reason        why the listing was taken down, may be null
     * @param adminUsername the administrator deciding
     * @return {@link ServiceResult#ok()} once the listing and its reports are settled
     */
    public ServiceResult takeDownReported(String reportId, String reason, String adminUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        return listingService.takeDownReported(reportId, reason, adminUsername);
    }

    // --- reads ---------------------------------------------------------------------------------

    /** The reports still waiting for a decision, oldest first; the queue of 3.9.2. */
    public List<ListingReport> openReports() {
        return reports.getOpenReports();
    }

    /** How many reports are still open; the badge of 3.9.8. */
    public long countOpen() {
        return reports.countOpenReports();
    }

    /**
     * Every report about one listing, in any state (3.9.3).
     *
     * @param listingId the listing, may be null
     */
    public List<ListingReport> forListing(String listingId) {
        return reports.getReportsForListing(listingId);
    }

    /**
     * Finds one report.
     *
     * @param reportId the report, may be null
     * @return the report, or empty when there is none
     */
    public Optional<ListingReport> find(String reportId) {
        if (reportId == null) {
            return Optional.empty();
        }
        return reports.findById(reportId);
    }
}
