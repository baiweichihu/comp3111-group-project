# HKUST Marketplace

## Activity 1 — Task 3 Requirements Analysis

**Admin use case specifications**

| | |
|---|---|
| Course | COMP 3111 |
| System | HKUST Marketplace |
| Author of this part | Linfeng |
| Date | 25 October 2026 |
| Specification style | Style 1, no subflows |

This file is Linfeng's part of the group submission.

- Buyer use case specifications, and the domain class diagram for the whole system: Jingren
- Seller use case specifications, and the consistency check of both diagrams: Wai Kin
- Admin use case specifications, and the team use case diagram: Linfeng

The team use case diagram is `Linfeng/use-case-diagram.drawio`. It has 10 use cases, and 5 of them take part for the Admin: `UC-C1 Manage Account`, `UC-C2 View Notifications`, `UC-A1 Administer Listings`, `UC-A2 Administer Users`, and `UC-A3 Monitor Platform`. This file specifies exactly those 5, under the same identifiers. The other 5 — `UC-C3`, `UC-C4`, `UC-C5`, `UC-B1`, and `UC-S1` — are specified by the other two members.

## 1. Style used by the whole group

Style 1 from the course handout. A specification has a basic flow and alternative flows. Extension points are written in `{braces}` on a line of their own. There is no Subflows section.

Every specification in this project also has Actor, Preconditions, and Postconditions, so the three members describe use cases the same way. Alternative flows are marked **variant** (a normal choice or a different success path) or **exception** (a rejection or a failure).

The five admin use cases are business goals, not screens. Approving a submission, editing a listing, adding a listing on behalf of a seller, taking a listing down, and deleting a listing are five activities of `Administer Listings`, written with the Activity pattern of the course handout (`While the admin has an activity to perform` / `If the REVIEW activity is selected`). That is why there is no `<<extend>>` and no `<<include>>` between them: the variants live inside one flow, not between two ovals.

The line between the three ovals follows the rule in `../CONVENTIONS.md` R3:

- `UC-A1 Administer Listings` is triggered by the material itself — a submission has arrived, or a listing needs correcting or removing — and it ends with a listing whose status or fields have changed.
- `UC-A2 Administer Users` is triggered by a person, not by material, and it ends with an account that has been created, or whose state or fields have changed. A listing is not touched by any of its flows except through BR-27.
- `UC-A3 Monitor Platform` is triggered by the admin's wish to inspect the platform or by an open report, and it ends with a decision recorded about the platform's content. It changes no listing and no account; the only data it changes is a review's visibility and a report's status.

The first two act on the accounts and the listings of the platform. The third is oversight, which leaves the platform as it was apart from the moderated piece. None of the three is a step of another.

## 2. Business rules

BR-1 to BR-17 are the shared rules in `Jingren/buyer-use-case-specifications.md` Section 2. The admin file reuses them unchanged; BR-18 to BR-29 are the admin rules that this task adds. The seller file adds its own in the same range convention, so the three parts together fix the rule set of the system.

### 2.1 Shared rules reused by the admin part

| Rule | What the admin part uses it for |
|---|---|
| BR-1 Password | A password set by an administrator for another account, and the password an administrator changes on their own account (UC-A2, UC-C1) |
| BR-2 Username | User search and uniqueness; the username is the identity of an account and is never edited (UC-A2) |
| BR-3 Full name | Correcting a user's full name (UC-A2), editing the administrator's own full name (UC-C1) |
| BR-4 Secrets | Every password the admin touches is stored only as a hash |
| BR-5 Role | An admin session cannot be opened with a buyer or seller account, and the reverse holds in the two other parts (UC-C1) |
| BR-6 What buyers can browse | Only Live listings are public, so an approval is what makes a listing visible (UC-A1) |
| BR-8 Borrow length | A Lend listing that the administrator adds or edits must carry a lending duration, because BR-8 measures every borrow on that listing against it (UC-A1) |
| BR-12 Review | One review per deal; hidden reviews are excluded from the seller's average (UC-A3) |
| BR-13 Report | One open report per buyer per listing, so a listing may carry several reports from different buyers (UC-A3) |
| BR-14 Price | The price of a listing the admin adds or edits (UC-A1) |
| BR-15 Account state | A deactivated account cannot sign in (UC-A2) |
| BR-17 Save failure | Every admin save in this file |

The status model in `Jingren/buyer-use-case-specifications.md` Section 3 is the contract. The admin part reads it and adds nothing to the listing transitions in Section 3.1 except the takedown that is already there (`Live, Reserved, or Lent → Removed`). The three additions listed in Section 2.3 are already merged into Sections 3.2, 6.1, and 6.3 of that file.

### 2.2 Rules added by the admin part

**BR-18 Admin account.** Administrator accounts are seeded. There is no registration screen, no administrator-creation function, and no administrator appears in the Manage All Users list, which covers buyers and sellers only (Task 3.3). An administrator edits only their own account, in UC-C1. An administrator may create buyer and seller accounts in UC-A2; this rule keeps administrator accounts out of every creation path.

**BR-19 Reason required.** A rejection of a listing, a takedown of a listing, and a hiding of a review each require a written reason: non-empty after trimming, at most 500 characters. The reason is stored with the record and is shown to the affected user. Approving, restoring, and dismissing a report require no reason.

**BR-20 Which action applies.** An action applies only to the state it belongs to:

| Action | Applies only when |
|---|---|
| Approve, reject a listing | the listing is `PendingReview` |
| Take down a listing | the listing is `Live`, `Reserved`, or `Lent` |
| Hide a review | the review is not hidden |
| Restore a review | the review is hidden |
| Dismiss a report, take down the reported listing | the report is `Open` |
| Deactivate an account | the account is active |
| Reactivate an account | the account is deactivated |

An action that does not apply is refused, the system says which state the record is in, and no data is changed.

**BR-21 Admin edit of a listing.** An administrator may edit the fields of any listing in any status. The same field rules apply as for the seller's Task 2.3 form: an item name, a category and a condition from the predefined lists, a description, a meet-up location from the predefined list, at most six photos, a price that meets BR-14 when the type is Sell, and a lending duration that meets BR-8 when the type is Lend. The type itself may be changed, and the fields that the new type requires are then checked. An edit never changes the listing status, and the seller is notified of what changed.

**BR-22 Listing added by an administrator.** The administrator chooses an active seller account, and the listing is stored under that seller with status `Live`, because the administrator is the approver and does not review their own entry. The system records that an administrator created the listing, so the seller can see that its authorship is not their own, and notifies the seller. The chosen account must be an active seller: a buyer, an administrator, or a deactivated seller cannot be chosen.

**BR-23 Effect of a takedown.** A takedown sets the listing to `Removed` and stores the reason. It notifies the seller, and it notifies every buyer who has a `Pending` or a `Countered` offer or an `InProgress` deal on that listing — the notification rule of Task 1.8, restricted to buyers with an active interest in that listing. The `Pending` and `Countered` offers on that listing become `Declined`, and the `InProgress` deals on it become `Cancelled` (Section 3.3 of the buyer part). A review that already exists is kept, because it belongs to a finished deal.

**BR-24 Permanent deletion of a listing.** A listing may be deleted permanently only when it has no `Accepted` offer, no `Deal`, and no `Pending` or `Countered` offer — that is, when it carries no trading history and nobody is waiting on it. The administrator types the listing title to confirm. The listing and its photos are removed from the system, and the seller is notified. When the condition does not hold, the takedown in BR-23 is the only removal available.

**BR-25 Effect of an account state change.** A deactivated account cannot sign in (BR-15), and a session that is already open is ended at that account's next request. Deactivation, reactivation, and an administrator's edit change no listing, no offer, no deal, and no review: an `InProgress` deal continues, and the other party is not blocked by it. Reactivation restores the ability to sign in and nothing else.

**BR-26 Administrator edit of an account.** The administrator may correct the full name (BR-3) and set a new password (BR-1, stored as a hash per BR-4). The username and the role are not editable. No current password is asked for, because the administrator does not know it — this is the one place where BR-16 does not apply. The user is notified.

**BR-27 Permanent deletion of an account.** An account may be deleted permanently only when it has no `InProgress` deal, no listing in status `Live`, `PendingReview`, `Reserved`, or `Lent`, and no offer in status `Pending`, `Countered`, or `Accepted`. The administrator types the username exactly to confirm. On deletion:

- the account is removed, together with its notifications, its offers, and its chat threads;
- its remaining listings — `Rejected`, `Sold`, `Given`, or `Removed` — keep their status, because a takedown is a decision about one listing and is not implied by the deletion of its seller; a listing that is `Live`, `PendingReview`, `Reserved`, or `Lent` blocks the deletion instead, so the administrator takes it down first in UC-A1;
- its finished deals and every review it wrote or received stay in the platform records, and keep showing the username;
- the username becomes available for a new registration, because BR-2 applies to the accounts that exist;
- the username kept on those records is a label for display, not the identity that ties a record to an account: an account registered later under the same username does not inherit those listings, deals or reviews, and its average rating counts only the reviews it receives itself.

**BR-28 Effect of hiding a review.** Hiding keeps the review, marks it hidden, and excludes it from the seller's average rating (BR-12). A hidden review is not shown on the seller profile and not on that seller's listing pages, and it is still listed in UC-A3 with its flag. Restoring clears the flag and recalculates the average. When every review of a seller is hidden, the average is shown as not yet rated. The buyer who wrote the review and the seller are notified of the decision, with the reason.

**BR-29 Report handling.** A report starts as `Open`. Dismissing sets it to `Dismissed`. A takedown of the reported listing, made from UC-A3, sets that report to `Actioned` and closes every other open report on the same listing in the same step. The buyer who filed the report is notified of the outcome. A dismiss never changes a listing; only a takedown does, and it does so through the takedown of BR-23.

### 2.3 Additions to the class diagram, already merged

1. `OfferStatus` gains one transition: an offer in `Pending` or `Countered` whose listing is removed becomes `Declined` (BR-23).
2. A `Review` gains a hidden flag, and `ListingReport` gains a status of `Open`, `Dismissed`, `Actioned` (BR-28, BR-29).
3. `NotificationCategory` gains `Submission` and `Moderation`, which only an administrator receives (the table in UC-C2).

## 3. Use case index

| ID | Use case in this file | Ovals | Task |
|---|---|---|---|
| UC-C1 | Manage Account (Admin) | 1 | 3.1, 3.4 |
| UC-C2 | View Notifications (Admin) | 1 | 3.6 |
| UC-A1 | Administer Listings | 1 | 3.2, 3.7 |
| UC-A2 | Administer Users | 1 | 3.3 |
| UC-A3 | Monitor Platform | 1 | 3.5, 3.8, Project Brief |

Five use cases, five ovals, one Admin actor. What used to be one screen each — logging in, editing the admin profile, working the approval queue, browsing every listing, editing a listing, adding a listing for a seller, taking a listing down, deleting a listing, managing users, reading all deals, reading all ratings, hiding a rating, handling reports, reading notifications — is now a step or an alternative flow inside one of these five.

Tasks covered:

| Task | Use case | Task | Use case |
|---|---|---|---|
| 3.1 Admin login | UC-C1 | 3.5 All deals record | UC-A3 |
| 3.2 Listing review and approval | UC-A1 | 3.6 Admin notifications | UC-C2 |
| 3.3 Manage all users | UC-A2 | 3.7 Manage all listings | UC-A1 |
| 3.4 Manage own profile | UC-C1 | 3.8 Seller ratings overview | UC-A3 |
| Handle reports (Brief) | UC-A3 | — | — |

Shared use cases. `UC-C1` and `UC-C2` are played by all three actors. `UC-A1`, `UC-A2`, and `UC-A3` are played by the Admin only. On the team diagram each shared use case is one oval with a line from every actor that takes part. This file writes the Admin view only; the Buyer view is in Jingren's part and the Seller view in Wai Kin's part.

**No relationships between the admin use cases.** 0 `<<extend>>`, 0 `<<include>>`, 0 generalization, matching the team diagram and `../CONVENTIONS.md` R1.

## 4. Detailed specifications

### UC-C1 Manage Account (Admin)

**Use Case:** Manage Account (Admin)

**Brief Description**

This use case describes how an administrator opens an admin session with the seeded account, changes the profile of that account, and closes the session. There is no registration: Task 3.1 asks for a login-only screen, so the welcome screen of the admin portal offers SIGN IN and nothing else, and the account itself is seeded by the system (BR-18). The three activities form one use case because they all act on one account record and they all depend on the same rules BR-1 to BR-5 and BR-15 to BR-17.

**Use-case Diagram**

`Admin -----> ( Manage Account )`

**Actor:** Admin. The person is a visitor before SIGN IN succeeds and a signed-in administrator afterwards. The use case is shared with the Buyer and the Seller, who have a REGISTER activity that the Admin does not have; on the team diagram the same oval has a line from each of the three actors.

**Preconditions**

The welcome screen of the admin portal can be opened.

For SIGN IN, an administrator account has been seeded (BR-18).

For EDIT PROFILE and SIGN OUT, an admin session is already open.

**Postconditions**

After SIGN IN, an admin session is open and the admin portal is shown. After SIGN OUT, the session is closed and the welcome screen is shown.

After EDIT PROFILE, the changed fields are stored and a new password is stored only as a hash (BR-4).

No account is ever created by this use case, because the admin has no REGISTER activity.

On failure or on cancel, the stored account is unchanged, no session is opened, and no session is closed.

**Basic Flow**

1. The use case begins when a person chooses to enter the admin portal.
2. The system shows the welcome screen, whose only activity is SIGN IN. There is no REGISTER activity (BR-18). When an admin session is already open, the system shows the admin portal instead and adds the activities EDIT PROFILE and SIGN OUT.
{Select Activity}
3. While the person has an activity to perform
3.1. If the SIGN IN activity is selected
3.1.1. The system displays the login form.
{Enter Credentials}
3.1.2. The administrator enters a username and a password.
{Submit Credentials}
3.1.3. The administrator submits the credentials.
3.1.4. The system finds an account with that username, checks the password against the stored hash (BR-4), checks that the account is an administrator account (BR-5), and checks the account state (BR-15).
3.1.5. The system opens an admin session and shows the admin portal. The flow of events continues at step 2.
3.2. If the EDIT PROFILE activity is selected
3.2.1. The system shows the current full name and the username. The username is read-only, and the password is never shown.
{Enter Profile Changes}
3.2.2. The administrator changes the full name, the password, or both. A password change includes the current password, the new password, and a confirmation.
{Save Profile}
3.2.3. The administrator saves.
3.2.4. The system checks BR-3 for a new full name and BR-16 for a new password.
3.2.5. The system stores the new full name and, if a password was changed, the new hash (BR-4).
3.2.6. The system confirms which fields were updated. The flow of events continues at step 3.
3.3. If the SIGN OUT activity is selected
3.3.1. The system asks the administrator to confirm.
3.3.2. On confirm, the system closes the session and shows the welcome screen. The flow of events continues at step 2.
4. The use case ends when the person leaves the admin portal.

**Alternative Flows**

**A1: Invalid Full Name** (exception)

At {Save Profile} if the new full name does not meet BR-3,

1. The system says that the full name cannot be empty and must be at most 80 characters.
2. The flow of events is resumed at {Enter Profile Changes}.

**A2: New Password Rejected** (exception)

At {Save Profile} if the new password does not meet BR-1, or the confirmation differs from it,

1. The system says which password rule failed, or that the two passwords do not match.
2. The password fields are cleared.
3. The flow of events is resumed at {Enter Profile Changes}.

**A3: Current Password Wrong** (exception)

At {Save Profile} if a new password was entered and the current password does not match the stored hash,

1. The system says that the current password is incorrect.
2. The password fields are cleared.
3. The flow of events is resumed at {Enter Profile Changes}.

**A4: Unknown User or Wrong Password** (exception)

At {Submit Credentials} if no account has that username, or the password does not match the stored hash,

1. The system says that the username or the password is incorrect. It does not say which one failed.
2. The flow of events is resumed at {Enter Credentials}.

**A5: Wrong Role** (exception)

At {Submit Credentials} if the username belongs to a buyer or to a seller,

1. The system says that this account cannot be used on the admin portal (BR-5).
2. The use case ends. No admin session is opened.

**A6: Deactivated Account** (exception)

At {Submit Credentials} if the account exists and is not active (BR-15),

1. The system says that the account is deactivated.
2. The use case ends. No admin session is opened.

**A7: Nothing Changed** (variant)

At {Save Profile} if no field was changed,

1. The system says that there is nothing to update.
2. The flow of events is resumed at {Enter Profile Changes}.

**A8: Cancel the Activity** (variant)

At any point between {Enter Credentials} and {Submit Credentials}, or between {Enter Profile Changes} and {Save Profile}, or at the confirmation of step 3.3.1,

1. The person cancels the activity.
2. The use case ends. Stored data is unchanged, no session is opened, and a session that was already open stays open.

### UC-C2 View Notifications (Admin)

**Use Case:** View Notifications (Admin)

**Brief Description**

This use case describes how an administrator reads the notification board. The other use cases create the notifications; this use case does not create them. The board is where the administrator learns that a submission is waiting, that a listing has been reported, and that an account has changed.

**Use-case Diagram**

`Admin -----> ( View Notifications )`

**Actor:** Admin. The use case is shared with the Buyer and the Seller; on the team diagram the same oval has a line from each of the three actors.

**Preconditions**

An admin session is open (UC-C1).

**Postconditions**

The notifications the administrator marks as read are stored as read. Notification text and time are unchanged. No other stored data is changed.

**Basic Flow**

1. The use case begins when the administrator opens the notification board.
2. The system shows this administrator's notifications, newest first. Each row shows a category, a title, a message, a timestamp, and whether it has been read.
3. The categories that reach an administrator are Submission, Moderation, Account, and System. An administrator receives no Offer, Chat, Reminder, or Rating notification.
{Filter}
4. The administrator may filter by category.
{Open Notification}
5. The administrator may open one notification, which jumps to the screen it belongs to: a submission opens the review queue of UC-A1, a report opens that report in UC-A3, and an account change opens that account in UC-A2.
{Mark Read}
6. The administrator may mark one notification as read, or mark all of the visible ones as read.
7. The system stores the read flag.
8. The use case ends when the administrator leaves the board.

The other use cases create these notifications for the administrator:

| Category | Created by | When it is created |
|---|---|---|
| Submission | UC-S1, seller part | A seller submits a listing, so a listing has status PendingReview. A listing that is submitted again after a rejection creates another one. |
| Moderation | UC-B1, buyer part (A4 Report a Listing) | A buyer files a report on a listing (BR-13), so one report has status Open |
| Moderation | UC-C4, seller part | A seller flags an inappropriate review |
| Account | UC-C1, buyer and seller parts | A new buyer or a seller account is registered |
| Account | UC-A2 | An administrator edits, deactivates, or reactivates an account. Only the affected user receives it. |
| Account | UC-A2 | An administrator deletes an account. Only the other administrators receive it, because the account no longer exists. |
| Account | UC-A1 | An administrator adds a listing on behalf of a seller, which changes that seller's record (BR-22) |
| System | any part | Any other announcement addressed to an administrator |

**Alternative Flows**

**A1: No Notifications** (variant)

At step 2 if the administrator has no notification,

1. The system shows an empty state.
2. The use case ends when the administrator leaves the board.

**A2: Filter Has No Rows** (variant)

At {Filter} if the chosen category has no notification,

1. The system shows an empty filtered list.
2. The flow of events is resumed at {Filter}.

**A3: Target No Longer Exists** (exception)

At {Open Notification} if the record the notification points to has been deleted — the account of a deleted user, or a listing that was deleted permanently,

1. The system says that the record is no longer in the system and marks the notification as read.
2. The flow of events is resumed at {Mark Read}. No new screen is opened.

**A4: Nothing Marked** (variant)

At {Mark Read} if the administrator changes the selection and then leaves without marking anything,

1. The system leaves every read flag unchanged.
2. The flow of events is resumed at {Mark Read}.

### UC-A1 Administer Listings (Admin)

**Use Case:** Administer Listings

**Brief Description**

This use case describes how an administrator acts on the listings of the system: work through the queue of submissions and approve or reject each one, with a mandatory written reason on a rejection; find any listing in any status and correct its details; add a listing on behalf of a seller for a support case; take a listing down with a written reason, which cancels the deals and closes the offers that depended on it; and delete a listing permanently when it carries no trading history. The use case is one business goal — the administrator is the authority on what may be listed — and the five activities are the ways that authority is exercised.

The extension points are {Open Queue}, {Select Submission}, {Review Action}, {Confirm Decision}, {Enter Rejection Reason}, {Browse All Listings}, {Filter Listings}, {Select Listing}, {Listing Action}, {Enter Listing Changes}, {Confirm Edit}, {Choose Seller}, {Enter Listing Details}, {Confirm Add}, {Enter Removal Reason}, {Confirm Removal}, {Confirm Delete}. They are one flow because they share one trigger (a listing needs a decision or a correction) and one end state (the listing's status or fields have changed, or nothing is stored).

**Use-case Diagram**

`Admin -----> ( Administer Listings )`

**Actor:** Admin. Only the administrator takes part. The seller posts the listing in UC-S1 and receives the notifications of this use case; the buyer who has an offer on a removed listing receives one too (BR-23). Neither of them is an actor here, because neither performs a step.

**Preconditions**

An admin session is open (UC-C1).

For the REVIEW activity, at least one listing has status `PendingReview` (otherwise A1 applies).

For a takedown, the listing is `Live`, `Reserved`, or `Lent` (BR-20, Section 3.1 of the buyer part).

For a permanent deletion, the conditions of BR-24 hold.

For the ADD LISTING activity, at least one active seller account exists, because a listing cannot be stored under any other account (BR-22).

**Postconditions**

After an approval, the listing has status `Live` and can be browsed (BR-6). After a rejection, the listing has status `Rejected` and the reason is stored with it. A Listing notification is stored for the seller in both cases.

After an edit, the listed fields hold the new values, the status is unchanged (BR-21), and the seller is notified.

After an addition, exactly one listing exists under the chosen seller with status `Live`, the record says that an administrator created it (BR-22), and the seller is notified.

After a takedown, the listing has status `Removed`, the reason is stored with it, the seller and every buyer with an active interest are notified, the open offers on it are `Declined`, and the `InProgress` deals on it are `Cancelled` (BR-23).

After a permanent deletion, the listing and its photos no longer exist, the seller is notified, and no deal, offer, or review that existed before is changed (BR-24).

On failure, on cancel, or on an action that does not apply, the stored listing, offers, and deals are unchanged.

**Basic Flow**

1. The use case begins when the administrator chooses to administer listings.
2. The system loads every listing with status `PendingReview`, oldest first, and shows for each one the title, the seller username, the seller full name, the category, the listing type, the meet-up location, the submitted date, the status, and a photo.
{Open Queue}
3. The system offers the activities REVIEW, BROWSE ALL LISTINGS, and ADD LISTING.
{Select Activity}
4. While the administrator has an activity to perform
4.1. If the REVIEW activity is selected
4.1.1. The administrator selects one submission.
{Select Submission}
4.1.2. The system shows every field of the listing with every photo, the seller's account record (username, full name, account state, number of live listings), and the reason of an earlier rejection if the listing was rejected before.
{Review Action}
4.1.3. The system offers APPROVE and REJECT.
4.1.4. The administrator chooses one of them.
{Confirm Decision}
4.1.5. The system asks the administrator to confirm the decision. For a rejection the system also asks for a written reason.
{Enter Rejection Reason}
4.1.6. The administrator confirms the decision and, for a rejection, enters the reason.
4.1.7. The system checks that the listing is still `PendingReview` (BR-20), that the seller account is active, and, for a rejection, that the reason meets BR-19.
4.1.8. The system sets the listing to `Live` on an approval, or to `Rejected` with the reason stored on a rejection (Section 3.1).
4.1.9. The system creates a Listing notification for the seller that states the decision and, on a rejection, repeats the reason.
4.1.10. The system confirms the decision, removes the row from the queue, and records which administrator decided it and when. The flow of events continues at step 3.
4.2. If the BROWSE ALL LISTINGS activity is selected
4.2.1. The system loads every listing in every status, newest first, and shows the title, the seller username, the category, the listing type, the price or the lending duration, the meet-up location, the posted date, the status, and the view count.
{Browse All Listings}
4.2.2. The administrator may filter by status, listing type, category, seller, and keyword, and the system keeps the listings that match, combining the filters with AND and matching the keyword against the title and the description, ignoring case.
{Filter Listings}
4.2.3. The administrator selects one listing.
{Select Listing}
4.2.4. The system shows every field of the listing, every photo, the number of views, the offers and the deals that the listing has carried with their statuses, and the reports filed against it.
{Listing Action}
4.2.5. The system offers the activities that the listing's status allows (BR-20, BR-24): EDIT LISTING in every status, REMOVE LISTING when the listing is `Live`, `Reserved`, or `Lent`, and DELETE LISTING when BR-24 holds.
4.2.6. The administrator chooses one of them.
4.2.7. If EDIT LISTING is selected
4.2.7.1. The system displays the listing form filled with the current values, with the seller field read-only.
{Enter Listing Changes}
4.2.7.2. The administrator changes any fields, including the listing type.
{Confirm Edit}
4.2.7.3. The administrator confirms the changes.
4.2.7.4. The system checks the fields against BR-14, BR-8, and the field rules of BR-21.
4.2.7.5. The system stores the new values and leaves the status unchanged.
4.2.7.6. The system creates a Listing notification for the seller that names the fields that changed.
4.2.7.7. The system confirms the change. The flow of events continues at step 4.
4.2.8. If REMOVE LISTING is selected
{Confirm Removal}
4.2.8.1. The system asks the administrator to confirm the takedown and to give the reason.
{Enter Removal Reason}
4.2.8.2. The administrator enters the reason and confirms.
4.2.8.3. The system checks that the status still allows a takedown (BR-20) and that the reason meets BR-19.
4.2.8.4. The system sets the listing to `Removed`, stores the reason, records which administrator did it and when, and applies BR-23: the open offers become `Declined`, the `InProgress` deals become `Cancelled`, and the seller and every buyer with an active interest are notified.
4.2.8.5. The system confirms the takedown. The flow of events continues at step 4.
4.2.9. If DELETE LISTING is selected
{Confirm Delete}
4.2.9.1. The system warns that the deletion is permanent, states what will be removed, and asks the administrator to type the listing title to confirm.
4.2.9.2. The administrator types the title and confirms.
4.2.9.3. The system checks that the typed title matches exactly and that BR-24 still holds.
4.2.9.4. The system removes the listing and its photos, records the deletion, and notifies the seller.
4.2.9.5. The system confirms the deletion. The flow of events continues at step 4.
4.3. If the ADD LISTING activity is selected
4.3.1. The system displays the empty listing form with a seller field and explains that the listing will be Live at once (BR-22).
{Choose Seller}
4.3.2. The administrator searches for and chooses an active seller account.
{Enter Listing Details}
4.3.3. The administrator fills in the same fields as the seller's Task 2.3 form: the listing type, the item name, the category, the condition, the description, the price when the type is Sell, the lending duration when the type is Lend, the meet-up location, and up to six photos.
{Confirm Add}
4.3.4. The administrator confirms.
4.3.5. The system checks the fields against BR-14, BR-8, BR-21, and BR-22, and checks again that the chosen account is an active seller.
4.3.6. The system stores the listing under the chosen seller with status `Live`, marks the record as created by an administrator, and records which administrator did it.
4.3.7. The system creates a Listing notification for the seller that names the listing and says that an administrator created it, and an Account notification for the seller's record as the notification table of UC-C2 states.
4.3.8. The system confirms the addition. The flow of events continues at step 4.
5. The use case ends when the administrator leaves the listing administration screen.

**Alternative Flows**

**A1: No Submission Waiting** (variant)

At {Open Queue} if no listing has status `PendingReview`,

1. The system shows an empty queue and says that nothing is waiting for review.
2. The system still offers BROWSE ALL LISTINGS and ADD LISTING. The flow of events is resumed at {Select Activity}.

**A2: Submission Already Decided** (exception)

At {Review Action} or {Confirm Decision} if the listing is no longer `PendingReview` — another administrator decided it, or the seller removed it, or it was taken down meanwhile,

1. The system says which status the listing is in now and that no decision is stored.
2. The system refreshes the queue.
3. The flow of events is resumed at {Open Queue}.

**A3: Seller Deactivated** (exception)

At {Review Action} if the seller account is deactivated (BR-25),

1. The system says that the seller is deactivated, and refuses APPROVE while that holds, because the listing would become public with a seller who cannot answer an offer.
2. The system still offers REJECT with a reason, and offers to open that account in UC-A2.
3. The flow of events is resumed at {Review Action}.

**A4: Rejection Reason Invalid** (exception)

At {Enter Rejection Reason} if the reason is empty after trimming or longer than 500 characters (BR-19),

1. The system says that a written reason is required and that it is at most 500 characters.
2. The flow of events is resumed at {Enter Rejection Reason}.

**A5: Cancel a Decision** (variant)

At the confirmation of step 4.1.5,

1. The administrator cancels.
2. The flow of events is resumed at {Review Action}. The listing keeps the status `PendingReview` and no reason is stored.

**A6: No Listing Matches** (variant)

At {Filter Listings} if no listing matches the criteria,

1. The system shows an empty result with the criteria that were applied.
2. The flow of events is resumed at {Filter Listings}.

**A7: Listing No Longer Editable** (exception)

At {Confirm Edit} if the listing was taken down or deleted while the form was open,

1. The system says what happened to the listing and stores nothing.
2. The flow of events is resumed at {Select Listing}.

**A8: Invalid Listing Field** (exception)

At {Confirm Edit} or {Confirm Add} if a field breaks its rule — the item name is empty, the category, the condition, or the meet-up location is not in the predefined list, the description is empty, more than six photos were attached, a sale price does not meet BR-14, or a lending duration does not meet BR-8,

1. The system says which field is wrong and which rule it breaks.
2. The flow of events is resumed at {Enter Listing Changes} or at {Enter Listing Details}.

**A9: Seller Cannot Be Chosen** (exception)

At {Choose Seller} if the chosen account is a buyer, an administrator, a deactivated seller, or does not exist,

1. The system says that only an active seller can own a listing and stores nothing (BR-22).
2. The flow of events is resumed at {Choose Seller}.

**A10: Takedown Does Not Apply** (exception)

At {Listing Action} or {Confirm Removal} if the listing is not `Live`, `Reserved`, or `Lent` — it is already `Removed`, or it is `PendingReview`, `Rejected`, `Sold`, or `Given`,

1. The system says which status the listing is in and that a takedown does not apply to it (BR-20).
2. The system offers DELETE LISTING when BR-24 holds. The flow of events is resumed at {Listing Action}.

**A11: Removal Reason Invalid** (exception)

At {Enter Removal Reason} if the reason is empty after trimming or longer than 500 characters (BR-19),

1. The system says that a written reason is required and that it is at most 500 characters.
2. The flow of events is resumed at {Enter Removal Reason}.

**A12: Listing Cannot Be Deleted** (exception)

At {Listing Action} or {Confirm Delete} if the listing carries a `Deal`, an `Accepted` offer, or a `Pending` or `Countered` offer (BR-24),

1. The system says which of these blocks the deletion, and that the trading record must be kept.
2. The system offers REMOVE LISTING instead when the status allows it.
3. The flow of events is resumed at {Listing Action}.

**A13: Typed Title Mismatch** (exception)

At {Confirm Delete} if the typed title differs from the listing title,

1. The system says that the title does not match and clears the field.
2. The flow of events is resumed at {Confirm Delete}.

**A14: Cancel the Activity** (variant)

At any point before step 4.1.6, 4.2.7.3, 4.2.8.2, 4.2.9.2, or 4.3.4,

1. The administrator cancels the activity.
2. The flow of events is resumed at {Select Activity}. Stored data is unchanged: no status is changed, no field is changed, and no notification is created.

### UC-A2 Administer Users (Admin)

**Use Case:** Administer Users

**Brief Description**

This use case describes how an administrator searches the accounts of the platform, creates one, corrects one, suspends one, restores one, and deletes one for good. It covers buyers and sellers. Administrator accounts are not in this list (BR-18); an administrator edits only their own account, in UC-C1.

**Use-case Diagram**

`Admin -----> ( Administer Users )`

**Actor:** Admin. Only the administrator takes part. A user whose account is created or changed receives a notification and, for a deactivation, loses the ability to sign in, but no user performs a step of this use case.

**Preconditions**

An admin session is open (UC-C1).

For EDIT, DEACTIVATE, REACTIVATE, and DELETE USER, an account has been selected and its state allows that action (BR-20).

For DELETE USER, the conditions of BR-27 hold.

For CREATE USER, no account is selected, because the account does not exist yet; the username that is typed must belong to no account (BR-2).

**Postconditions**

After a creation, the account exists with an active state, a lower-case username that no other account holds (BR-2), a full name that meets BR-3, and the password stored as a hash (BR-1, BR-4); the new user is notified. No administrator account is created by this use case (BR-18).

After an edit, the new full name and, if it was reset, the new password hash are stored (BR-4, BR-26), and the user is notified. The username and the role are unchanged.

After a deactivation, the account is inactive, it cannot sign in (BR-15), an open session of it is ended at its next request, and no listing, offer, deal, or review is changed (BR-25).

After a reactivation, the account is active again and can sign in. Nothing else is restored, because nothing else was changed.

After a permanent deletion, the account is gone, the username is free again, the records listed in BR-27 are handled as that rule states, and the user can no longer sign in because there is no account.

On failure, on cancel, or on an action that does not apply, the stored account is unchanged.

**Basic Flow**

1. The use case begins when the administrator chooses to manage the users of the system.
2. The system loads every buyer and seller account, newest first, and shows for each one the username, the full name, the role, the account state (active or deactivated), the registration date, the number of listings by status, the number of finished deals, and, for a seller, the average rating.
3. The system does not list administrator accounts (BR-18).
{Filter Users}
4. The administrator may filter by role, by account state, and by a keyword, and the system keeps the accounts that match, matching the keyword against the username and the full name, ignoring case.
{Select User}
5. The administrator selects one account.
6. The system shows the account record: the username, the full name, the role, the state, the registration date, the optional residence hall or the optional bio and preferred meet-up places, the listings with their statuses, the deals with their statuses, and the reviews it wrote and received.
{User Action}
7. The system offers the activities that the account allows (BR-20, BR-27): EDIT USER in both states, DELETE USER in both states when BR-27 holds, DEACTIVATE when the account is active, and REACTIVATE when it is deactivated. CREATE USER is offered whether or not an account is selected, because the account it produces does not exist yet.
{Select Activity}
8. While the administrator has an activity to perform
8.1. If the EDIT USER activity is selected
8.1.1. The system shows the full name as an editable field, an empty new-password field, and the username and the role as read-only fields. The password is never shown.
{Enter User Changes}
8.1.2. The administrator corrects the full name, sets a new password for the user, or both.
{Save User Changes}
8.1.3. The administrator saves.
8.1.4. The system checks BR-3 for the full name and BR-1 for a new password (BR-26).
8.1.5. The system stores the new full name and, when a password was set, the new hash (BR-4).
8.1.6. The system creates an Account notification for the user that says which fields an administrator changed. It does not state the password.
8.1.7. The system confirms the change. The flow of events continues at step 6.
8.2. If the DEACTIVATE activity is selected
{Confirm Deactivation}
8.2.1. The system explains that the user will not be able to sign in and that no listing, deal, or review will change, and asks the administrator to confirm.
8.2.2. The administrator confirms.
8.2.3. The system checks that the account is still active (BR-20).
8.2.4. The system sets the account to inactive and ends any session of that account at its next request (BR-25).
8.2.5. The system creates an Account notification for the user.
8.2.6. The system confirms the change. The flow of events continues at step 6.
8.3. If the REACTIVATE activity is selected
{Confirm Reactivation}
8.3.1. The system asks the administrator to confirm.
8.3.2. The administrator confirms.
8.3.3. The system checks that the account is still deactivated (BR-20).
8.3.4. The system sets the account to active and creates an Account notification for the user.
8.3.5. The system confirms the change. The flow of events continues at step 6.
8.4. If the DELETE USER activity is selected
{Confirm Delete User}
8.4.1. The system warns that the deletion is permanent, lists exactly what will be removed and what will be kept (BR-27), and asks the administrator to type the username of the account to confirm.
8.4.2. The administrator types the username and confirms.
8.4.3. The system checks that the typed username matches exactly and that BR-27 still holds.
8.4.4. The system removes the account together with its notifications, its offers, and its chat threads, leaves its remaining listings, its finished deals, and its reviews in place as BR-27 states, and records the deletion, its time, and the administrator who made it.
8.4.5. The system creates an Account notification for the other administrators, because the deleted account can no longer receive one, and confirms the deletion. The system returns to the user list without that account, and the flow of events continues at step 2.
8.5. If the CREATE USER activity is selected
8.5.1. The system shows an empty form: a username, a full name, a role of buyer or seller, and a password with a confirmation field. No administrator account can be created here (BR-18).
{Enter New Account}
8.5.2. The administrator fills the form and saves.
8.5.3. The system checks BR-2 for the username, BR-3 for the full name, and BR-1 for the password, which is stored as a hash (BR-4).
8.5.4. The system creates the account as active, with the username in lower case, and creates an Account notification for it.
8.5.5. The system confirms the creation. The flow of events continues at step 2, and the new account appears in the list.
9. The use case ends when the administrator leaves the manage-users screen.

**Alternative Flows**

**A1: No Account to Show** (variant)

At step 2 if the system has no buyer and no seller account,

1. The system shows an empty state.
2. The use case ends when the administrator leaves the screen.

**A2: No Match** (variant)

At {Filter Users} if no account matches the criteria,

1. The system shows an empty result with the criteria that were applied.
2. The flow of events is resumed at {Filter Users}.

**A3: Invalid Full Name** (exception)

At {Save User Changes} if the new full name does not meet BR-3,

1. The system says that the full name cannot be empty and must be at most 80 characters.
2. The flow of events is resumed at {Enter User Changes}.

**A4: New Password Rejected** (exception)

At {Save User Changes} if the new password does not meet BR-1,

1. The system says which password rule failed.
2. The password field is cleared.
3. The flow of events is resumed at {Enter User Changes}.

**A5: Nothing Changed** (variant)

At {Save User Changes} if neither the full name nor the password was entered,

1. The system says that there is nothing to update.
2. The flow of events is resumed at {Enter User Changes}.

**A6: Account Already Changed** (exception)

At {User Action} or inside 8.2 to 8.4 if the action no longer applies — the account was deactivated, reactivated, or deleted by another administrator, or the account is already in the state the action would produce,

1. The system says which state the account is in now and that no change is stored (BR-20).
2. The system refreshes the account record, or returns to the user list when the account no longer exists.
3. The flow of events is resumed at {Select User}.

**A7: Deletion Refused** (exception)

At {Confirm Delete User} if BR-27 does not hold — the account is a party to a deal in status `InProgress`, it owns a listing that is `Live`, `PendingReview`, `Reserved`, or `Lent`, or it has an offer in status `Pending`, `Countered`, or `Accepted`,

1. The system lists which of these records block the deletion and says that the trading record must be kept.
2. Nothing is deleted. The system offers DEACTIVATE instead.
3. The flow of events is resumed at {User Action}.

**A8: Typed Username Mismatch** (exception)

At {Confirm Delete User} if the typed username differs from the username of the account, in any letter's case,

1. The system says that the username does not match and clears the field.
2. The flow of events is resumed at {Confirm Delete User}.

**A9: Cancel a Confirmation** (variant)

At the confirmation inside 8.2.1, 8.3.1, or 8.4.1,

1. The administrator cancels the confirmation.
2. The flow of events is resumed at {Select Activity}. Stored data is unchanged.

**A10: Cancel the Activity** (variant)

At any point before 8.1.3, 8.2.2, 8.3.2, 8.4.2, or 8.5.2,

1. The administrator leaves the activity.
2. The flow of events is resumed at {Select Activity}. Stored data is unchanged.

**A11: Username Already Taken** (exception)

At {Save New Account} if the typed username belongs to an existing account, in any letter's case,

1. The system says that the username is taken (BR-2).
2. The other fields keep what was entered. The flow of events is resumed at {Enter New Account}.

**A12: New Account Rejected** (exception)

At {Save New Account} if the full name does not meet BR-3, or the password does not meet BR-1, or the two password fields differ,

1. The system says which rule failed and clears the password fields.
2. The flow of events is resumed at {Enter New Account}.

### UC-A3 Monitor Platform (Admin)

**Use Case:** Monitor Platform

**Brief Description**

This use case describes how an administrator keeps an eye on what the system has produced: read every deal that the buyers and the sellers agreed, read every rating that buyers gave, and work the queue of reports that buyers and sellers filed. Except for a rating that the administrator hides or restores, and a report that the administrator dismisses or actions, the use case changes nothing: it is oversight, and the decisions it records are about content that already exists.

**Use-case Diagram**

`Admin -----> ( Monitor Platform )`

**Actor:** Admin. Only the administrator takes part. The buyer who files a report and the seller who is reported receive the outcome as a notification (BR-29); neither performs a step here, and the takedown of a reported listing is performed through UC-A1.

**Preconditions**

An admin session is open (UC-C1).

For the ALL RATINGS activity, at least one review exists (otherwise A1 applies).

For the OPEN REPORTS activity, at least one report has status `Open` (otherwise A1 applies).

**Postconditions**

After reading the deals, the ratings, or the reports, no stored data is changed.

After a hiding or a restoring of a review, the hidden flag is stored, the seller's average rating is recalculated from the reviews that are not hidden (BR-12, BR-28), and the buyer and the seller are notified.

After a dismissal, the report has status `Dismissed`, and no listing is changed.

After a takedown from a report, the report has status `Actioned`, every other open report on the same listing is closed in the same step (BR-29), and the listing, its offers, and its deals are exactly what the takedown in BR-23 and UC-A1 produces.

On failure or on cancel, the stored review, report, listing, offer, and deal are unchanged.

**Basic Flow**

1. The use case begins when the administrator opens the monitoring screen.
2. The system offers the activities ALL DEALS, ALL RATINGS, and OPEN REPORTS, and shows how many open reports there are.
{Select Activity}
3. While the administrator has an activity to perform
3.1. If the ALL DEALS activity is selected
3.1.1. The system loads every deal in the system, newest first, and shows the item title, the buyer username, the seller username, the deal type (Bought, Borrowed, or Received), the start date, the return or completion date where there is one, and the status (InProgress, Completed, Returned, or Cancelled).
3.1.2. The administrator may filter by deal type, by status, by a date range, by buyer, by seller, and by a keyword, and the system keeps the deals that match, combining the filters with AND and matching the keyword against the item title, the buyer username, and the seller username, ignoring case.
{Filter Deals}
3.1.3. The administrator applies the criteria.
{Open Deal}
3.1.4. The administrator may open one row. The system shows the full record: the listing with its fields, both parties, every status the deal has passed with its time, the review when the deal has one, and the reports on that listing.
3.1.5. Reading a deal changes no data. A review that the administrator finds inappropriate is hidden in the ALL RATINGS activity, not here. The flow of events continues at step 3.
3.2. If the ALL RATINGS activity is selected
3.2.1. The system loads every review on the platform, newest first, and shows the seller username, the buyer username, the item title, the rating from 1 to 5, the comment, the date, its hidden flag, and, for a hidden review, the reason it was hidden and which administrator hid it.
{Filter Ratings}
3.2.2. The administrator may filter by seller, by buyer, by rating score, and by a date range, and the system keeps the reviews that match.
{Select Rating}
3.2.3. The administrator selects one review.
3.2.4. The system shows the review in full with the deal it belongs to, the seller's average rating before and after the action, and any earlier moderation of that seller's reviews.
{Rating Action}
3.2.5. The system offers HIDE when the review is visible and RESTORE when it is hidden (BR-20, BR-28).
3.2.6. The administrator chooses the action.
{Confirm Rating Action}
3.2.7. The system asks the administrator to confirm and, on HIDE, to give the reason.
{Enter Hide Reason}
3.2.8. The administrator enters the reason and confirms.
3.2.9. The system checks that the action still applies (BR-20) and, on HIDE, that the reason meets BR-19.
3.2.10. The system stores the hidden flag and the reason, recalculates the seller's average rating from the reviews that are not hidden, and records which administrator made the decision and when.
3.2.11. The system creates a Rating notification for the buyer and for the seller that states the decision and, on a hiding, the reason.
3.2.12. The system confirms the change and refreshes the row. The flow of events continues at step 3.
3.3. If the OPEN REPORTS activity is selected
3.3.1. The system loads every report with status `Open`, oldest first, and shows the listing title, the seller username, the reporting buyer, the reason, the time of the report, the listing's current status, and how many other open reports that listing carries.
{Select Report}
3.3.2. The administrator selects one report.
3.3.3. The system shows the listing as a buyer sees it, the report in full, every earlier report on the same listing with the decision that was taken and by whom, and the seller's record with the number of reviews and the average rating.
{Report Action}
3.3.4. The system offers DISMISS and TAKE DOWN. TAKE DOWN is offered only when the listing is `Live`, `Reserved`, or `Lent` (BR-20).
3.3.5. The administrator chooses one of them.
{Confirm Report Action}
3.3.6. The system asks the administrator to confirm and, on a takedown, to give the reason.
{Enter Takedown Reason}
3.3.7. The administrator confirms and enters the reason when it is asked for.
3.3.8. The system checks that the report is still `Open`, that the action applies, and, on a takedown, that the reason meets BR-19.
3.3.9. On DISMISS the system sets the report to `Dismissed` and changes no listing (BR-29).
3.3.10. On TAKE DOWN the system runs the takedown of UC-A1 step 4.2.8.4 on that listing with that reason, and sets this report and every other open report on the same listing to `Actioned` (BR-23, BR-29).
3.3.11. The system creates a Moderation notification for the buyer who filed each report that this action closed, stating the outcome.
3.3.12. The system confirms the decision and removes the row from the queue. The flow of events continues at step 3.
4. The use case ends when the administrator leaves the monitoring screen.

**Alternative Flows**

**A1: Nothing to Show** (variant)

At 3.1.1, 3.2.1, or 3.3.1 if there is no deal, no review, or no open report,

1. The system shows an empty state and says what the activity would list.
2. The flow of events is resumed at {Select Activity}.

**A2: No Match** (variant)

At {Filter Deals} or {Filter Ratings} if no row matches the criteria,

1. The system shows an empty result with the criteria that were applied.
2. The flow of events is resumed at {Filter Deals} or at {Filter Ratings}.

**A3: Rating Action Does Not Apply** (exception)

At {Rating Action} or {Confirm Rating Action} if the review is already hidden and HIDE is chosen, or it is visible and RESTORE is chosen, because another administrator changed it meanwhile,

1. The system says in which state the review is now and that no change is stored (BR-20).
2. The system refreshes the row.
3. The flow of events is resumed at {Select Rating}.

**A4: Hide Reason Invalid** (exception)

At {Enter Hide Reason} if the reason is empty after trimming or longer than 500 characters (BR-19),

1. The system says that a written reason is required and that it is at most 500 characters.
2. The flow of events is resumed at {Enter Hide Reason}.

**A5: Report Already Handled** (exception)

At {Report Action} or {Confirm Report Action} if the report is no longer `Open` — another administrator handled it, or the listing it names was removed so every report on it was closed (BR-29),

1. The system says who handled the report and how, and that no second decision is stored.
2. The system refreshes the queue.
3. The flow of events is resumed at {Select Report}.

**A6: Takedown Does Not Apply** (exception)

At {Report Action} if the reported listing is not `Live`, `Reserved`, or `Lent` — it is already `Removed`, or it is `Sold`, `Given`, `Rejected`, or `PendingReview`,

1. The system says which status the listing is in, and that the takedown cannot run on it (BR-20).
2. The system still offers DISMISS, and offers to open the listing in UC-A1.
3. The flow of events is resumed at {Report Action}.

**A7: Takedown Reason Invalid** (exception)

At {Enter Takedown Reason} if the reason is empty after trimming or longer than 500 characters (BR-19),

1. The system says that a written reason is required and that it is at most 500 characters.
2. The flow of events is resumed at {Enter Takedown Reason}.

**A8: Cancel a Decision** (variant)

At any point before 3.2.8 or 3.3.7,

1. The administrator cancels.
2. The flow of events is resumed at {Select Activity}. The review, the report, the listing, the offers, and the deals are unchanged.

## 5. Consistency with the other two parts

The admin part must not contradict the two others, so these are the points it depends on. Each is stated as the rule the other part has to keep.

| Point | Where the admin part uses it | What the other part must hold |
|---|---|---|
| Buyer notification on a takedown | BR-23, UC-A1 step 4.2.8.4 | The buyer part's notification table already says a Listing notification reaches a buyer whose offer or deal is on a listing the admin removes. That is exactly the buyer set of BR-23. |
| Deal cancelled by a takedown | BR-23 | Section 3.3 of the buyer part already has `Cancelled … removed by admin`. |
| Review hidden by moderation | BR-28, UC-A3 | BR-12 already excludes hidden reviews from the average. The buyer part's postcondition for a review mentions the average "from the reviews that are not hidden", so the two agree. |
| Report status | BR-29, UC-A3 step 3.3.10 | The buyer part stores a report with status `Open` (UC-B1 A4) and never changes it. Only UC-A3 closes it. |
| A seller's edit after a rejection | UC-A1 A2, Section 2.3 item 1 | Wai Kin's `Provide Item` decides whether editing a `Rejected` listing returns it to `PendingReview`. If it does, the new submission appears in the admin queue at step 2 and creates a new Submission notification; the admin part needs no change. |
| A seller's removal of a listing with a deal | UC-A2 A7, BR-27 | The seller's removal must not be possible on a listing with an `InProgress` deal, or BR-23 and BR-27 would race. |
| Administrator-added listing | BR-22, UC-A1 step 4.3.6 | The seller part must show such a listing in My Listings with status `Live`, so the seller can maintain it. |
| Owner of a decision | UC-A1 step 4.1.10, UC-A3 step 3.2.10 | The class diagram needs the deciding administrator and the time on the listing decision, the review flag, and the report, so two administrators cannot silently overwrite each other. |

## 6. Summary of the flows

| Use case | Activities in the basic flow | Alternative flows | Of which exception |
|---|---|---|---|
| UC-C1 Manage Account (Admin) | SIGN IN, EDIT PROFILE, SIGN OUT | 8 | 6 |
| UC-C2 View Notifications (Admin) | list, filter, open, mark read | 4 | 1 |
| UC-A1 Administer Listings | REVIEW (approve / reject), BROWSE ALL LISTINGS, EDIT, REMOVE, DELETE, ADD LISTING | 14 | 10 |
| UC-A2 Administer Users | search, CREATE USER, EDIT USER, DEACTIVATE, REACTIVATE, DELETE USER | 12 | 7 |
| UC-A3 Monitor Platform | ALL DEALS, ALL RATINGS (hide / restore), OPEN REPORTS (dismiss / take down) | 8 | 5 |

Reading the table: an activity is one branch of the `While the admin has an activity to perform` loop, and it is never a separate oval, because it does not satisfy all four tests of `../CONVENTIONS.md` R3 on its own.

## 7. What the admin part deliberately does not do

Three capabilities of the Project Brief are deliberately absent, and each absence is a decision rather than an omission.

1. **No admin registration.** Task 3.1 asks for a login-only screen. There is no REGISTER branch in UC-C1, and BR-18 says the account is seeded. No flow of this file creates an administrator account.
2. **No administrator in the user list.** Task 3.3 says "all registered users (buyers and sellers)". BR-18 keeps administrator accounts out of UC-A2, so an administrator cannot deactivate, edit, or delete another administrator, and cannot lock themselves out of the system.
3. **No reading of chat threads.** Task 3 lists no oversight of messages. The admin part therefore has no access to `ChatThread`, and UC-A3 reads deals, ratings, and reports only. A future requirement to moderate chat would be a new activity of `UC-A3 Monitor Platform`, not a new use case, because it would share the trigger and the end state of oversight.

## 8. Decisions taken

1. **Admin "add user" activity (added 4 November 2026).** The Project Brief says administrators can manage users including "add", while Task 3.3 lists only view, edit, deactivate, and delete. `UC-A2` now covers the brief: CREATE is step 8.5, with the same field checks as registration (BR-1, BR-2, BR-3) and the two alternative flows A11 and A12. BR-18 keeps administrator accounts out of every creation path, so only buyers and sellers are created.
2. **A listing added by an administrator is Live at once (decided, BR-22).** The alternative was to send it to `PendingReview` like a seller's listing, which would let the administrator approve their own entry. The decision keeps UC-A1 step 4.3.6 and BR-22 as written.
3. **Permanent deletion keeps the history (decided, BR-27).** The account row is removed while its finished deals and its reviews stay and keep the username, because a full cascade would change the other party's deal history and the seller's average rating retroactively, against the record-keeping intent of BR-12. The class diagram should show that `Deal` and `Review` keep the party's username rather than depending on the account row.
4. **A takedown keeps the reviews that already exist (decided, BR-23).** A review belongs to a finished deal, BR-12 allows one review per deal, and the listing's removal does not undo the deal, so the review stays and is only removable through the hiding of BR-28.
5. **Who decided (open, low risk).** UC-A1, UC-A2, and UC-A3 all record the deciding administrator. The class diagram carries no such attribute, and with a seeded single admin the attribute is not observable. It is kept in this specification because Task 3.1 only guarantees one seeded account "during development", so a second administrator is possible later.
2. **The status model and the enumerations.** BR-23 needs one row in the offer status model (`Pending` or `Countered` → admin removes the listing → `Declined`); `NotificationCategory` needs `Submission` and `Moderation`; `ListingReport` needs `ListingReportStatus`; and `Review` needs a hidden flag. Jingren owns the class diagram and Sections 3.2 and 6.3 of his file. The additions are listed together in Section 2.3 above so they can be merged in one pass.
3. **Who decided.** UC-A1, UC-A2, and UC-A3 all record the deciding administrator. The class diagram currently carries no such attribute, and with a seeded single admin it is not observable. It is kept in this specification because Task 3.1 only guarantees one seeded account "during development", so a second administrator is possible later.
4. **A listing added by an administrator is Live at once** (BR-22). The alternative is to send it to `PendingReview` like a seller's listing, which would let the administrator approve their own entry. If the group prefers the queue, only step 4.3.6 and BR-22 change.
5. **Permanent deletion keeps history** (BR-27). The account row is removed while finished deals and reviews stay and keep the username. If the group prefers a full cascade, the seller's average rating and the buyer's deal history change retroactively, which contradicts BR-12's record-keeping intent. The class diagram should show that `Deal` and `Review` keep the party's username rather than depending on the account row.
