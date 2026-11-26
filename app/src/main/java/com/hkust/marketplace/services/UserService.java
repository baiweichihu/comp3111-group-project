package com.hkust.marketplace.services;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.models.AuditEntry;
import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.models.ListingStatus;
import com.hkust.marketplace.models.NotificationCategory;
import com.hkust.marketplace.models.Offer;
import com.hkust.marketplace.models.OfferStatus;
import com.hkust.marketplace.models.ReferenceData;
import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;
import com.hkust.marketplace.repository.AuditRepository;
import com.hkust.marketplace.repository.DealRepository;
import com.hkust.marketplace.repository.ListingRepository;
import com.hkust.marketplace.repository.OfferRepository;
import com.hkust.marketplace.repository.UserRepository;
import com.hkust.marketplace.utils.AdminGuard;
import com.hkust.marketplace.utils.PasswordHasher;
import com.hkust.marketplace.utils.SessionManager;
import com.hkust.marketplace.validation.PasswordPolicy;
import com.hkust.marketplace.validation.UserValidator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Account rules for the admin portal and for the two registration screens (9.5.4).
 *
 * <p>Everything here answers one of four questions: may this account be created, may its fields be
 * changed, may its state be changed, and may it be removed. Each answer is a
 * {@link ServiceResult}, so a controller shows the refusal without deciding it.
 *
 * <p>Three rules shape the class:
 * <ul>
 *   <li><strong>No administrator is created here</strong> (BR-18). Registration is open to buyers
 *       and sellers only, and an administrator edits only their own account.</li>
 *   <li><strong>Removal is guarded, not forced</strong> (BR-27). {@link #deletionBlockers(String)}
 *       names every record that stands in the way; a deletion that has a blocker is refused with
 *       those sentences and changes nothing.</li>
 *   <li><strong>What survives a deletion survives on purpose</strong> (BR-27). Listings, deals and
 *       reviews stay and keep the username as a display label; the account's notifications and
 *       offers go, and an audit entry records that the account was removed and by whom.</li>
 * </ul>
 *
 * <p>A deletion writes to three tables, so it runs inside one transaction (9.5.9): either the
 * account, its notifications, its offers and the audit entry are all gone or written together, or
 * none of them changed.
 *
 * <p>No JavaFX type appears here (9.5.10).
 */
public final class UserService {

    private final Database database;
    private final UserRepository users;
    private final ListingRepository listings;
    private final DealRepository deals;
    private final OfferRepository offers;
    private final AuditRepository audits;
    private final NotificationService notifications;

    /**
     * @param database      the open database, used for the transactions of this service
     * @param users         accounts
     * @param listings      listings, read to decide whether a deletion is allowed
     * @param deals         deals, read for the same reason
     * @param offers        offers, read for the same reason and removed with the account
     * @param audits        the append-only trail
     * @param notifications the board a decision is announced on
     */
    public UserService(Database database, UserRepository users, ListingRepository listings,
                       DealRepository deals, OfferRepository offers, AuditRepository audits,
                       NotificationService notifications) {
        this.database = database;
        this.users = users;
        this.listings = listings;
        this.deals = deals;
        this.offers = offers;
        this.audits = audits;
        this.notifications = notifications;
    }

    // --- creation ------------------------------------------------------------------------------

    /**
     * Creates a buyer or a seller account (UC-A2 step 8.5, and the two registration screens).
     *
     * <p>The checks run in the order the form presents its fields: username, full name, password,
     * confirmation. The username is stored in lower case (1.2.3), which is also how it is compared,
     * so {@code Alice} and {@code alice} cannot become two accounts. The account starts active and
     * receives an Account notification of its own creation.
     *
     * @param username        the requested login name, may be null
     * @param fullName        the display name, may be null
     * @param rawPassword     the password as typed, may be null
     * @param confirmPassword the same password typed again, may be null
     * @param role            the account type; buyers and sellers only (BR-18)
     * @return {@link ServiceResult#ok()} once the account is stored, otherwise the first failure
     */
    public ServiceResult register(String username, String fullName, String rawPassword,
                                  String confirmPassword, UserRole role) {
        return register(username, fullName, rawPassword, confirmPassword, role, null, null, null);
    }

    /**
     * Creates an account together with the profile details a registration form collects.
     *
     * <p>The buyer's form asks for a residence hall; the seller's asks for a preferred meet-up point
     * and a short biography. They are written on the account at creation rather than in a second
     * update, so a registration either produces the whole account or none of it.
     *
     * @param username        the requested login name, may be null
     * @param fullName        the display name, may be null
     * @param rawPassword     the password as typed, may be null
     * @param confirmPassword the same password typed again, may be null
     * @param role            the account type; buyers and sellers only (BR-18)
     * @param residenceHall   the buyer's residence, or null
     * @param preferredMeetup the seller's preferred meet-up point, or null
     * @param bio             the seller's biography, or null
     * @return {@link ServiceResult#ok()} once the account is stored, otherwise the first failure
     */
    public ServiceResult register(String username, String fullName, String rawPassword,
                                  String confirmPassword, UserRole role, String residenceHall,
                                  String preferredMeetup, String bio) {
        if (role != UserRole.BUYER && role != UserRole.SELLER) {
            return ServiceResult.refused("Only buyer and seller accounts can be created.");
        }
        String name = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        if (name.isEmpty()) {
            return ServiceResult.refused("A username is required.");
        }
        if (users.usernameExists(name)) {
            return ServiceResult.refused("Username already taken.");
        }
        Optional<String> nameFailure = UserValidator.validateFullName(fullName);
        if (nameFailure.isPresent()) {
            return ServiceResult.refused(nameFailure.get());
        }
        Optional<String> passwordFailure = PasswordPolicy.validate(rawPassword);
        if (passwordFailure.isPresent()) {
            return ServiceResult.refused(passwordFailure.get());
        }
        if (!Objects.equals(rawPassword, confirmPassword)) {
            return ServiceResult.refused("Passwords do not match.");
        }

        User account = new User(name, fullName.trim(), rawPassword, role);
        if (residenceHall != null && !residenceHall.isBlank()) {
            account.setResidenceHall(residenceHall.trim());
        }
        if (preferredMeetup != null && !preferredMeetup.isBlank()) {
            account.setPreferredMeetup(preferredMeetup.trim());
        }
        if (bio != null && !bio.isBlank()) {
            account.setBio(bio.trim());
        }
        users.insert(account);
        notifications.send(name, "Account created",
                "Your " + role.getLabel().toLowerCase(Locale.ROOT) + " account has been created.",
                NotificationCategory.ACCOUNT, "account", account.getId());
        return ServiceResult.ok();
    }

    // --- editing -------------------------------------------------------------------------------

    /* 2.2.1 Editing or removing an account is an administrator action: the guard runs before the
     * target is read, so its refusals cannot be used to probe which accounts exist. */
    /**
     * Corrects the full name of an account and, when one was typed, sets a new password (BR-26).
     *
     * <p>The username and the role are not editable, and no current password is asked for: the
     * administrator does not know it, which is the one place BR-16 does not apply. An empty password
     * field means the stored one stays, which is the usual case when only the name is being
     * corrected.
     *
     * @param actorUsername   the administrator making the change, for the notification's wording
     * @param targetUsername  the account being edited, may be null
     * @param newFullName     the corrected display name, may be null
     * @param newRawPassword  the new password, or null/empty to keep the stored one
     * @param confirmPassword the new password typed again; checked only when a password was typed
     * @return {@link ServiceResult#ok()} once the account is written back
     */
    public ServiceResult editAccount(String actorUsername, String targetUsername, String newFullName,
                                     String newRawPassword, String confirmPassword) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<User> found = find(targetUsername);
        if (found.isEmpty()) {
            return ServiceResult.refused(noSuchAccount(targetUsername));
        }
        Optional<String> nameFailure = UserValidator.validateFullName(newFullName);
        if (nameFailure.isPresent()) {
            return ServiceResult.refused(nameFailure.get());
        }
        boolean passwordTyped = newRawPassword != null && !newRawPassword.isEmpty();
        if (passwordTyped) {
            Optional<String> passwordFailure = PasswordPolicy.validate(newRawPassword);
            if (passwordFailure.isPresent()) {
                return ServiceResult.refused(passwordFailure.get());
            }
            if (!Objects.equals(newRawPassword, confirmPassword)) {
                return ServiceResult.refused("Passwords do not match.");
            }
        }

        User account = found.get();
        account.setFullName(newFullName.trim());
        if (passwordTyped) {
            /* BR-4: the setter hashes, so no raw password reaches the row. */
            account.setRawPassword(newRawPassword);
        }
        users.update(account);
        notifications.send(account.getUsername(), "Account updated",
                actorUsername + " updated your account details.",
                NotificationCategory.ACCOUNT, "account", account.getId());
        return ServiceResult.ok();
    }

    /**
     * Saves the administrator's own profile, which is the same edit seen from the other side
     * (UC-C1 step 3.2).
     *
     * <p>A password change is the one place BR-16 applies to an administrator: the current
     * password is asked for because the administrator knows it, and it is checked against the
     * stored hash (A3). Correcting the name alone asks for no password, and the password is left
     * alone when its fields are empty.
     *
     * <p>Nothing changed is refused (A7) instead of being written, so a save that changes nothing
     * adds no "Account updated" notification. Re-typing the stored password as the new one counts
     * as nothing changed: the account would be written back with a fresh hash of the same secret,
     * which is not a change the administrator can see.
     *
     * @param username           the administrator editing their own account
     * @param currentRawPassword the password they signed in with, or null when the password is
     *                           not being changed
     * @param newFullName        the corrected display name, may be null
     * @param newRawPassword     the new password, or null/empty to keep the stored one
     * @param confirmPassword    the new password typed again; checked only when one was typed
     * @return {@link ServiceResult#ok()} once the profile is written back
     */
    public ServiceResult updateOwnProfile(String username, String currentRawPassword,
                                          String newFullName, String newRawPassword,
                                          String confirmPassword) {
        Optional<User> found = find(username);
        if (found.isEmpty()) {
            return ServiceResult.refused(noSuchAccount(username));
        }
        User account = found.get();
        boolean passwordTyped = newRawPassword != null && !newRawPassword.isEmpty();
        String storedName = account.getFullName() == null ? "" : account.getFullName();
        String typedName = newFullName == null ? "" : newFullName.trim();
        if (!passwordTyped && typedName.equals(storedName)) {
            if (currentRawPassword != null && !currentRawPassword.isEmpty()) {
                /* 3.4.3 A current password was typed, but no new one came with it. An account cannot
                 * be left without a password (BR-1), so the sentence says what to do instead of
                 * leaving the reader to guess that clearing the field is impossible. */
                return ServiceResult.refused("An account always keeps a password: enter a new one,"
                        + " or clear the current password field.");
            }
            /* 3.4.7 A7: no field changed, so nothing is written and no notification is sent. */
            return ServiceResult.refused("There is nothing to update.");
        }
        if (passwordTyped) {
            if (currentRawPassword == null || currentRawPassword.isEmpty()) {
                /* 3.4.3 BR-16: a password change is confirmed with the current password. */
                return ServiceResult.refused("Enter your current password to set a new one.");
            }
            if (!PasswordHasher.verify(currentRawPassword, account.getPasswordHash())) {
                /* 3.4.4 A3: the typed current password does not reproduce the stored hash. */
                return ServiceResult.refused("The current password is not correct.");
            }
            if (typedName.equals(storedName)
                    && PasswordHasher.verify(newRawPassword, account.getPasswordHash())) {
                /* 3.4.7 A7 The new password is the stored one and the name is unchanged, so the
                 * form would write the same account back with a fresh hash of the same secret:
                 * nothing the user can see changes. It is refused with the same sentence as an
                 * untouched form, which is what makes the two cases indistinguishable on screen. */
                return ServiceResult.refused("There is nothing to update.");
            }
        }
        /* Editing someone else's account stays on editAccount, which only an administrator may
         * call. This path is the signed-in user writing their own row, buyer or administrator. */
        User signedIn = SessionManager.getCurrentUser();
        if (signedIn == null || !account.getUsername().equals(signedIn.getUsername())) {
            return ServiceResult.refused("Sign in to update your own profile.");
        }
        if (!SessionManager.refresh(users::findByUsername)) {
            return ServiceResult.refused(AdminGuard.SESSION_ENDED);
        }
        Optional<String> nameFailure = UserValidator.validateFullName(newFullName);
        if (nameFailure.isPresent()) {
            return ServiceResult.refused(nameFailure.get());
        }
        if (passwordTyped) {
            Optional<String> passwordFailure = PasswordPolicy.validate(newRawPassword);
            if (passwordFailure.isPresent()) {
                return ServiceResult.refused(passwordFailure.get());
            }
            if (!Objects.equals(newRawPassword, confirmPassword)) {
                return ServiceResult.refused("Passwords do not match.");
            }
        }
        account.setFullName(typedName);
        if (passwordTyped) {
            account.setRawPassword(newRawPassword);
        }
        users.update(account);
        notifications.send(account.getUsername(), "Account updated",
                account.getUsername() + " updated your account details.",
                NotificationCategory.ACCOUNT, "account", account.getId());
        return ServiceResult.ok();
    }

    /**
     * Saves the seller's own profile, including the seller-only biography and meet-up preference.
     *
     * <p>A password change requires the current password and a matching confirmation. The username
     * and role remain unchanged, and an empty new-password field leaves the stored hash alone.
     *
     * @param username           the signed-in seller
     * @param currentRawPassword the current password when changing it
     * @param newFullName        the seller's display name
     * @param newRawPassword     the new password, or null/empty to keep the current one
     * @param confirmPassword    confirmation of the new password
     * @param bio                the seller biography, empty or at most 500 characters
     * @param preferredMeetup    a campus meet-up location, or empty
     * @return success once the profile is stored, otherwise the first validation failure
     */
    public ServiceResult updateSellerProfile(String username, String currentRawPassword,
                                             String newFullName, String newRawPassword,
                                             String confirmPassword, String bio,
                                             String preferredMeetup) {
        return updateSellerProfileWithMeetups(username, currentRawPassword, newFullName,
                newRawPassword, confirmPassword, bio,
                preferredMeetup == null || preferredMeetup.isBlank()
                        ? List.of() : List.of(preferredMeetup.trim()));
    }

    /**
     * Saves the seller's own profile with zero or more preferred campus meet-up locations.
     *
     * @param username           the signed-in seller
     * @param currentRawPassword the current password when changing it
     * @param newFullName        the seller's display name
     * @param newRawPassword     the new password, or null/empty to keep the current one
     * @param confirmPassword    confirmation of the new password
     * @param bio                the seller biography, empty or at most 500 characters
     * @param preferredMeetups   the selected campus meet-up locations
     * @return success once the profile is stored, otherwise the first validation failure
     */
    public ServiceResult updateSellerProfileWithMeetups(String username, String currentRawPassword,
                                                        String newFullName, String newRawPassword,
                                                        String confirmPassword, String bio,
                                                        List<String> preferredMeetups) {
        User signedIn = SessionManager.getCurrentUser();
        if (signedIn == null || username == null
                || !username.equalsIgnoreCase(signedIn.getUsername())) {
            return ServiceResult.refused("Sign in to update your own profile.");
        }
        if (!SessionManager.refresh(users::findByUsername)) {
            return ServiceResult.refused(AdminGuard.SESSION_ENDED);
        }

        Optional<User> found = find(username);
        if (found.isEmpty()) {
            return ServiceResult.refused(noSuchAccount(username));
        }
        User account = found.get();
        if (account.getRole() != UserRole.SELLER) {
            return ServiceResult.refused("Only a seller can update a seller profile.");
        }

        Optional<String> nameFailure = UserValidator.validateFullName(newFullName);
        if (nameFailure.isPresent()) {
            return ServiceResult.refused(nameFailure.get());
        }
        String typedBio = bio == null ? "" : bio.trim();
        if (typedBio.length() > 500) {
            return ServiceResult.refused("Bio must be at most 500 characters.");
        }
        if (preferredMeetups == null) {
            return ServiceResult.refused("Choose valid preferred meet-up locations.");
        }
        List<String> typedMeetups = preferredMeetups.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(location -> !location.isEmpty())
                .distinct()
                .toList();
        if (typedMeetups.size() != preferredMeetups.size()
                || !ReferenceData.HKUST_LOCATIONS.containsAll(typedMeetups)) {
            return ServiceResult.refused("Choose valid preferred meet-up locations.");
        }

        boolean passwordTyped = newRawPassword != null && !newRawPassword.isEmpty();
        if (passwordTyped) {
            if (currentRawPassword == null || currentRawPassword.isEmpty()) {
                return ServiceResult.refused("Enter your current password to set a new one.");
            }
            if (!PasswordHasher.verify(currentRawPassword, account.getPasswordHash())) {
                return ServiceResult.refused("The current password is not correct.");
            }
            Optional<String> passwordFailure = PasswordPolicy.validate(newRawPassword);
            if (passwordFailure.isPresent()) {
                return ServiceResult.refused(passwordFailure.get());
            }
            if (!Objects.equals(newRawPassword, confirmPassword)) {
                return ServiceResult.refused("Passwords do not match.");
            }
        }

        String typedName = newFullName.trim();
        if (typedName.equals(account.getFullName())
                && typedBio.equals(account.getBio() == null ? "" : account.getBio())
                && typedMeetups.equals(account.getPreferredMeetupLocations())
                && (!passwordTyped
                        || PasswordHasher.verify(newRawPassword, account.getPasswordHash()))) {
            return ServiceResult.refused("There is nothing to update.");
        }

        account.setFullName(typedName);
        account.setBio(typedBio.isEmpty() ? null : typedBio);
        account.setPreferredMeetupLocations(typedMeetups);
        if (passwordTyped) {
            account.setRawPassword(newRawPassword);
        }
        users.update(account);
        SessionManager.login(account);
        notifications.send(account.getUsername(), "Account updated",
                account.getUsername() + " updated your account details.",
                NotificationCategory.ACCOUNT, "account", account.getId());
        return ServiceResult.ok();
    }

    // --- state ---------------------------------------------------------------------------------

    /**
     * Deactivates an account (3.3.6, BR-20, BR-25).
     *
     * <p>The account keeps every record it owns: an InProgress deal continues, and nothing is
     * reassigned. What changes is only the ability to sign in, which {@link AuthService} checks as
     * its last step.
     *
     * @param targetUsername the account, may be null
     * @return {@link ServiceResult#ok()} once the account is inactive
     */
    public ServiceResult deactivate(String targetUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<User> found = find(targetUsername);
        if (found.isEmpty()) {
            return ServiceResult.refused(noSuchAccount(targetUsername));
        }
        User account = found.get();
        if (!account.isActive()) {
            return ServiceResult.refused(account.getUsername() + " is already deactivated.");
        }
        account.setActive(false);
        users.update(account);
        /* 3.6.8 The account is told what happened to it. The administrator who pressed the button is
         * not a recipient: the notice is about the account that can no longer sign in, and the
         * deactivated user only reads it after the account is activated again. */
        notifications.send(account.getUsername(), "Account deactivated",
                "Your account was deactivated by an administrator."
                        + " You cannot sign in until it is activated again.",
                NotificationCategory.ACCOUNT, "account", account.getId());
        return ServiceResult.ok();
    }

    /**
     * Enables a deactivated account again (3.3.7, BR-20, BR-25).
     *
     * @param targetUsername the account, may be null
     * @return {@link ServiceResult#ok()} once the account can sign in again
     */
    public ServiceResult activate(String targetUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<User> found = find(targetUsername);
        if (found.isEmpty()) {
            return ServiceResult.refused(noSuchAccount(targetUsername));
        }
        User account = found.get();
        if (account.isActive()) {
            return ServiceResult.refused(account.getUsername() + " is already active.");
        }
        account.setActive(true);
        users.update(account);
        /* 3.6.8 The account reads both notices — the one written when it was deactivated and this
         * one — the next time it signs in. */
        notifications.send(account.getUsername(), "Account activated",
                "Your account was activated again. You can sign in as before.",
                NotificationCategory.ACCOUNT, "account", account.getId());
        return ServiceResult.ok();
    }

    // --- deletion ------------------------------------------------------------------------------

    /**
     * Names every record that blocks a permanent deletion (3.3.9, BR-27).
     *
     * <p>The three checks run in a fixed order — deals, then listings, then offers — so that the
     * same account always produces the same list, which is what a test can assert on.
     *
     * @param targetUsername the account, may be null
     * @return one readable sentence per blocking record; empty when the deletion may go ahead
     */
    public List<String> deletionBlockers(String targetUsername) {
        List<String> blockers = new ArrayList<>();
        Optional<User> found = find(targetUsername);
        if (found.isEmpty()) {
            return blockers;
        }
        String userId = found.get().getId();

        for (Deal deal : deals.getDealsForUserId(userId)) {
            if (deal.getStatus() == DealStatus.IN_PROGRESS) {
                blockers.add("Deal " + deal.getId() + " (" + deal.getListingTitle()
                        + ") is still in progress.");
            }
        }
        for (Listing listing : listings.getListingsBySellerId(userId)) {
            ListingStatus status = listing.getStatus();
            if (status == ListingStatus.LIVE || status == ListingStatus.PENDING_REVIEW
                    || status == ListingStatus.RESERVED || status == ListingStatus.LENT) {
                blockers.add("Listing " + listing.getId() + " (" + listing.getTitle()
                        + ") is " + status.getLabel() + ".");
            }
        }
        for (Offer offer : offers.getOffersForUserId(userId)) {
            OfferStatus status = offer.getStatus();
            if (status == OfferStatus.PENDING || status == OfferStatus.COUNTERED
                    || status == OfferStatus.ACCEPTED) {
                blockers.add("Offer " + offer.getId() + " on " + offer.getListingTitle()
                        + " is " + status.getLabel() + ".");
            }
        }
        return blockers;
    }

    /**
     * What the screen says when a permanent deletion is blocked (3.3.9 A7, BR-27).
     *
     * <p>{@link #deletionBlockers(String)} names the records; this adds the advice that goes under
     * them, so the wording of a refusal is decided beside the rule that produced it rather than in
     * the dialog. The caller shows the text and changes nothing.
     *
     * @param targetUsername the account, may be null
     * @return the paragraph to show, or empty when nothing blocks the deletion
     */
    public Optional<String> deletionRefusal(String targetUsername) {
        List<String> blockers = deletionBlockers(targetUsername);
        if (blockers.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(String.join("\n", blockers)
                + "\n\nThe trading record has to be kept. Deactivate the account instead, "
                + "or take its listings down first in Manage All Listings.");
    }

    /**
     * Removes an account permanently (3.3.8, BR-27).
     *
     * <p>Refused while {@link #deletionBlockers(String)} is not empty. On success the account, its
     * notifications and its offers are removed and an audit entry records who removed it; its
     * listings, deals and reviews stay, keeping the username as a display label. The three writes
     * happen in one transaction (9.5.9): a failure at any step leaves the account in place.
     *
     * <p>The caller has already asked the administrator to type the username, which is the
     * confirmation BR-27 requires; passing it here keeps that check testable without a dialog.
     *
     * @param actorUsername     the administrator performing the deletion
     * @param targetUsername    the account to delete, may be null
     * @param confirmedUsername the username the administrator typed, as typed
     * @return {@link ServiceResult#ok()} once the account is gone, otherwise the reasons it is not
     */
    public ServiceResult deleteAccount(String actorUsername, String targetUsername,
                                       String confirmedUsername) {
        Optional<String> denied = AdminGuard.denial(users::findByUsername);
        if (denied.isPresent()) {
            return ServiceResult.refused(denied.get());
        }
        Optional<User> found = find(targetUsername);
        if (found.isEmpty()) {
            return ServiceResult.refused(noSuchAccount(targetUsername));
        }
        User account = found.get();
        List<String> blockers = deletionBlockers(account.getUsername());
        if (!blockers.isEmpty()) {
            return ServiceResult.refused(blockers);
        }
        if (confirmedUsername == null || !confirmedUsername.equals(account.getUsername())) {
            return ServiceResult.refused("Type the username exactly to confirm the deletion.");
        }

        database.inTransaction(connection -> {
            audits.insert(new AuditEntry(AuditEntry.ACCOUNT_DELETED, account.getUsername(),
                    actorUsername,
                    "Account, notifications and offers removed; listings, deals and reviews kept."));
            notifications.removeFor(account.getUsername());
            offers.removeForUserId(account.getId());
            users.removeById(account.getId());
        });
        notifyRemainingAdmins(actorUsername, account.getUsername());
        return ServiceResult.ok();
    }

    // --- reads ---------------------------------------------------------------------------------

    /**
     * Every account, in no particular order; the screen of 3.3 filters this by role (BR-18).
     *
     * @return a new list on every call
     */
    public List<User> allUsers() {
        return users.getAllUsers();
    }

    /**
     * The accounts of one role.
     *
     * @param role the role to keep
     */
    public List<User> usersByRole(UserRole role) {
        return users.getUsersByRole(role);
    }

    /* 2.3.2 The three filters of the Manage Users screen (3.3.3) are answered here rather than in
     * the controller, which only reads its combo boxes and lays out rows. The words below are the
     * choices those boxes offer, so the screen and the rule cannot drift apart. */

    /** The role filter left unset. */
    public static final String ANY_ROLE = "All roles";

    /** The account-state filter left unset. */
    public static final String ANY_STATE = "All states";

    /** The account-state filter set to the accounts that can sign in. */
    public static final String ACTIVE_STATE = "Active";

    /** The account-state filter set to the accounts that cannot. */
    public static final String DEACTIVATED_STATE = "Deactivated";

    /**
     * The choices the role filter offers.
     *
     * <p>Administrators are absent because no row may show one (BR-18).
     *
     * @return the labels, in the order the combo shows them
     */
    public List<String> roleFilterOptions() {
        return List.of(ANY_ROLE, UserRole.BUYER.getLabel(), UserRole.SELLER.getLabel());
    }

    /**
     * The choices the account-state filter offers.
     *
     * @return the labels, in the order the combo shows them
     */
    public List<String> stateFilterOptions() {
        return List.of(ANY_STATE, ACTIVE_STATE, DEACTIVATED_STATE);
    }

    /**
     * The accounts the Manage Users screen lists (3.3.3).
     *
     * <p>Administrators never appear, whatever the filters say (BR-18). The three filters are
     * ANDed: the role label narrows by account type, the state label by whether the account can
     * sign in, and the keyword is matched against the username and the full name without regard to
     * case. A label the combo does not offer is treated as unset rather than as an error, so a
     * stale value left by a rebuilt screen hides nothing.
     *
     * <p>Newest account first (UC-A2 step 2); an account without a creation time sorts last instead
     * of failing the comparison.
     *
     * @param roleLabel  one of {@link #roleFilterOptions()}, or null for any role
     * @param stateLabel one of {@link #stateFilterOptions()}, or null for any state
     * @param keyword    text to look for in the username or the full name, may be null or blank
     * @return the matching accounts, newest first; a new list on every call
     */
    public List<User> visibleUsers(String roleLabel, String stateLabel, String keyword) {
        UserRole role = roleFromLabel(roleLabel);
        Boolean active = activeFromLabel(stateLabel);
        String needle = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);

        List<User> visible = new ArrayList<>();
        for (User account : users.getAllUsers()) {
            if (account.getRole() == UserRole.ADMIN) {
                continue;
            }
            if (role != null && account.getRole() != role) {
                continue;
            }
            if (active != null && account.isActive() != active) {
                continue;
            }
            if (!needle.isEmpty()
                    && !containsIgnoreCase(account.getUsername(), needle)
                    && !containsIgnoreCase(account.getFullName(), needle)) {
                continue;
            }
            visible.add(account);
        }
        visible.sort(Comparator.comparing(User::getCreatedAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return visible;
    }

    /**
     * Tells whether the three filter values narrow the list at all.
     *
     * <p>The screen needs the answer to choose between "there is no such account yet" and "nothing
     * matches the filters" (3.3.3 A1 and A2).
     *
     * @param roleLabel  one of {@link #roleFilterOptions()}, or null
     * @param stateLabel one of {@link #stateFilterOptions()}, or null
     * @param keyword    text to look for in the username or the full name, may be null or blank
     * @return true when at least one filter is set
     */
    public boolean filtersAccounts(String roleLabel, String stateLabel, String keyword) {
        return !ANY_ROLE.equals(roleLabel) || !ANY_STATE.equals(stateLabel)
                || (keyword != null && !keyword.trim().isEmpty());
    }

    private static UserRole roleFromLabel(String label) {
        for (UserRole role : UserRole.values()) {
            if (role != UserRole.ADMIN && role.getLabel().equals(label)) {
                return role;
            }
        }
        return null;
    }

    private static Boolean activeFromLabel(String label) {
        if (ACTIVE_STATE.equals(label)) {
            return Boolean.TRUE;
        }
        if (DEACTIVATED_STATE.equals(label)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private static boolean containsIgnoreCase(String value, String lowerCaseNeedle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerCaseNeedle);
    }

    /**
     * Finds one account by login name, ignoring case.
     *
     * @param username the name to look up, may be null
     * @return the account, or empty when there is none
     */
    public Optional<User> find(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return users.findByUsername(username);
    }

    /**
     * Finds one account by its stored identifier.
     *
     * <p>Needed where only the identifier is at hand: a notification records the record it points
     * at as an id ({@code U1}) rather than as a login name, so the admin notification board cannot
     * use {@link #find(String)} to open the account a notification names (Task 3.6).
     *
     * @param userId the identifier to look up; may be null
     * @return the account, or empty when there is none
     */
    public Optional<User> findById(String userId) {
        if (userId == null || userId.isBlank()) {
            return Optional.empty();
        }
        return users.findById(userId);
    }

    private static String noSuchAccount(String username) {
        return "There is no account with the username " + username + ".";
    }

    /* 3.3.8 UC-A2 step 8.4.5: the deleted account can no longer receive a notification, so the
     * administrators that remain are told instead. The one who performed the deletion is left out,
     * because the confirmation dialog already told them. */
    private void notifyRemainingAdmins(String actorUsername, String deletedUsername) {
        String message = "An administrator deleted the account of @" + deletedUsername + ".";
        for (User admin : users.getUsersByRole(UserRole.ADMIN)) {
            if (actorUsername != null && admin.getUsername().equalsIgnoreCase(actorUsername)) {
                continue;
            }
            notifications.send(admin.getUsername(), "Account deleted", message,
                    NotificationCategory.ACCOUNT);
        }
    }
}
