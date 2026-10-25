# HKUST Marketplace

## Activity 1 — Task 2 Requirements Analysis

**Seller use case specifications**

| | |
|---|---|
| Course | COMP 3111 |
| System | HKUST Marketplace |
| Author of this part | Wai Kin |
| Date | 25 October 2026 |
| Specification style | Style 1, no subflows |

This file is Wai Kin's part of the group submission.

- Buyer use case specifications, and the domain class diagram for the whole system: Jingren
- Seller use case specifications, and the consistency check of both diagrams: Wai Kin
- Admin use case specifications, and the team use case diagram: Linfeng

The team use case diagram is `Linfeng/use-case-diagram.drawio`. It has 10 use cases, and 6 of them take part for the Seller: `UC-C1 Manage Account`, `UC-C2 View Notifications`, `UC-C3 Chat`, `UC-C4 Rate Seller`, `UC-C5 Fulfil Deal`, and `UC-S1 Provide Item`. This file specifies exactly those 6, under the same identifiers. The other 4 — `UC-B1 Acquire Item` and `UC-A1`, `UC-A2`, `UC-A3` — are specified by the other two members.

## 1. Style used by the whole group

Style 1 from the course handout. A specification has a basic flow and alternative flows. Extension points are written in `{braces}` on a line of their own. There is no Subflows section.

Every specification in this project also has Actor, Preconditions, and Postconditions, so the three members describe use cases the same way. Alternative flows are marked **variant** (a normal choice or a different success path) or **exception** (a rejection or a failure).

The six seller use cases are business goals, not screens. Registering, signing in, editing the profile, and signing out are four activities of `Manage Account`. Posting a listing, editing it, deleting it, and reading its statistics are the activities of `Provide Item`, which ends when the listing is posted and maintained. Accepting, declining, and countering an incoming offer are the activities of `Fulfil Deal`, which starts from a stored request and ends when the deal reaches a terminal status. They all use the Activity pattern of the course handout (`While the actor has an activity to perform` / `If the CREATE activity is selected`). That is why there is no `<<extend>>` and no `<<include>>` between them: the variants live inside one flow, not between two ovals.

The line between the six ovals follows the rule in `../CONVENTIONS.md` R3:

- `UC-S1 Provide Item` is triggered by the seller's wish to put an item on the market. It ends when the listing exists in `PendingReview`, or when its fields have changed, or when it has been deleted, or when the seller has read its statistics. It never answers a request.
- `UC-C5 Fulfil Deal` is triggered by a request that already exists on one of the seller's listings. It ends when the offer, the deal, and the listing reach a terminal state. It never creates a listing.
- `UC-C1`, `UC-C2`, `UC-C3`, and `UC-C4` are shared with the other two roles, and each member writes their own role view of the same oval.

A sub-task that is simply performed by some sellers and not by others — a counter instead of an accept, a deletion instead of an edit — is a branch, not a separate oval.

## 2. Business rules

BR-1 to BR-17 are the shared rules in `Jingren/buyer-use-case-specifications.md` Section 2. The seller file reuses them unchanged. BR-18 to BR-29 are the admin rules in `Linfeng/admin-use-case-specifications.md` Section 2.2. This file adds BR-30 to BR-40, which are the seller rules. The three parts together fix the rule set of the system.

### 2.1 Shared rules reused by the seller part

| Rule | What the seller part uses it for |
|---|---|
| BR-1 Password | Registration, a password change, and the password the seller sets at sign-in time (UC-C1) |
| BR-2 Username | Registration, and uniqueness across buyers, sellers, and admins (UC-C1) |
| BR-3 Full name | Registration and profile edit (UC-C1) |
| BR-4 Secrets | Every password is stored only as a hash (UC-C1, UC-A2 when an admin resets it) |
| BR-5 Role | A buyer or an admin account cannot open a seller session, and the reverse holds in the two other parts (UC-C1) |
| BR-6 What buyers can browse | A listing the seller posts becomes visible only after the admin approves it, so `PendingReview` is not public (UC-S1) |
| BR-7 View count | The `views` metric of the seller statistics (UC-S1, VIEW STATS) |
| BR-8 Borrow length | The requested period of a borrow request, and the counter period the seller proposes (UC-C5, UC-C3) |
| BR-9 One open offer | The accept check: at most one open offer per buyer per listing (UC-C5) |
| BR-10 First claim wins | The decline of a giveaway claim returns the listing to `Live` (UC-C5) |
| BR-11 Chat | One thread per buyer per listing, message length, retained history (UC-C3) |
| BR-12 Review | One review per deal; hidden reviews are excluded from the seller's average (UC-C4) |
| BR-14 Price | The price of a new listing, an edited listing, and a counter price (UC-S1, UC-C5, UC-C3) |
| BR-15 Account state | A deactivated seller cannot sign in (UC-C1) |
| BR-16 Profile edit | The full name and password part of the seller profile (UC-C1, extended by BR-30) |
| BR-17 Save failure | Every seller save in this file |

The status model in `Jingren/buyer-use-case-specifications.md` Section 3 is the contract. The seller part reads it and adds nothing to it. In particular, the seller part uses only the transitions that Section 3.1, 3.2, and 3.3 already list.

### 2.2 Rules added by the seller part

**BR-30 Seller profile fields.** A seller may change the full name, the password, the bio, and the preferred meet-up locations. The username and the role are not editable. The bio is empty or at most 500 characters after trimming. The preferred meet-up locations are a set drawn from `MeetupLocation`, possibly empty. The full name and password checks remain BR-3 and BR-16.

**BR-31 Listing field rules.** The item name is 1 to 100 characters after trimming. The category and the condition are values of `ItemCategory` and `ItemCondition`. The description is 1 to 2000 characters after trimming. The meet-up location is a value of `MeetupLocation`. The required field set depends on the listing type: a Sell listing requires a price that meets BR-14 and has no lending duration; a Lend listing requires a lending duration that meets BR-33 and has no price; a Giveaway listing has neither a price nor a lending duration.

**BR-32 Photos.** A listing carries at most six photos. The order is the order in which the seller attached them. A photo that is not replaced keeps its position in an edit.

**BR-33 Lending duration.** A Lend listing requires a lending duration of at least 5 seconds (the testing minimum of Task 1.5) and at most 90 days. Every borrow request on that listing is measured against it (BR-8).

**BR-34 Edit restriction.** A listing in status `Reserved`, `Sold`, `Lent`, or `Given` cannot be edited. A listing that carries a `Pending` or `Countered` offer may be edited only after the seller confirms, and every buyer with such an offer is notified of the change. A listing in any other status is edited without a confirmation beyond the ordinary save.

**BR-35 Resubmission.** Saving an edit of a listing whose status is `Rejected` returns it to `PendingReview` and creates a new `Submission` notification for the administrators. The earlier rejection reason is kept on the record, so the reviewer sees it.

**BR-36 Deletion.** A listing may be deleted by its seller only when it carries no `Deal`, no `Accepted` offer, and no `Pending` or `Countered` offer. `Declined` and `Withdrawn` offers do not block a deletion. Deletion removes the listing and its photos permanently and is confirmed by typing the listing title.

**BR-37 Counter.** Only a `Pending` sale offer or borrow request can be countered. A counter carries a price that meets BR-14, or a period that meets BR-8. A counter sets the offer to `Countered` and leaves the listing `Live`, because a counter is not an acceptance. A giveaway claim cannot be countered.

**BR-38 Atomic accept.** The check that the listing is still `Live` and the offer still `Pending`, the offer update, the deal creation, and the listing update are one atomic step. Two accepts on the same listing cannot both succeed.

**BR-39 Reply and flag.** A reply to a review is 1 to 1000 characters after trimming, and there is at most one reply per review. A flag reason is 1 to 500 characters after trimming, and a seller has at most one open flag per review. A reply and a flag do not change the rating, the review text, or the seller's average.

**BR-40 Statistics.** Views is the BR-7 count summed over the seller's listings. Offers received is the number of offers, borrow requests, and claims ever stored on the seller's listings. Completed deals is the number of deals in status `Completed` or `Returned`. Average rating is the BR-12 average over the reviews that are not hidden. The seller may choose a period: the last 7 days, the last 30 days, or all time.

## 3. Status model used by the seller part

The transitions are exactly the ones in `Jingren/buyer-use-case-specifications.md` Section 3. This table restates only the rows the seller part touches, so the two files can be read side by side.

| Seller or system action | From | To |
|---|---|---|
| Accept a sale offer | `Pending` offer, `Live` listing | `Accepted` offer, `InProgress` deal, `Reserved` listing |
| Accept a borrow request | `Pending` request, `Live` listing | `Accepted` request, `InProgress` deal, `Reserved` listing, or `Lent` when the start time has already passed |
| Accept a giveaway claim | `Pending` claim, `Reserved` listing | `Accepted` claim, `InProgress` deal, listing stays `Reserved` |
| Decline a sale or lend offer | `Pending` offer | `Declined` offer, listing stays `Live` |
| Decline a giveaway claim | `Pending` claim, `Reserved` listing | `Declined` claim, listing returns to `Live` |
| Counter | `Pending` offer | `Countered` offer, listing stays `Live` |
| Borrow start time (system) | `Reserved` lend listing | `Lent` |
| Buyer returns, or due time passes (system) | `Lent` listing | `Returned` deal, `Live` listing |
| Buyer marks a sale or giveaway complete | `Reserved` listing | `Completed` deal, `Sold` or `Given` listing |
| Admin removes the listing | `Live`, `Reserved`, or `Lent` | `Removed` listing, open offers `Declined`, `InProgress` deals `Cancelled` |

`Sold`, `Given`, and `Removed` are terminal for the seller. The seller has no transition out of them.

## 4. Use case index

| ID | Use case in this file | Ovals | Task |
|---|---|---|---|
| UC-C1 | Manage Account (Seller) | 1 | 2.1, 2.2, 2.6 |
| UC-C2 | View Notifications (Seller) | 1 | 2.7 |
| UC-C3 | Chat (Seller) | 1 | 2.5, Project Brief |
| UC-C4 | Rate Seller (Seller) | 1 | 2.9 |
| UC-C5 | Fulfil Deal (Seller) | 1 | 2.5 |
| UC-S1 | Provide Item | 1 | 2.3, 2.4, 2.8 |

Six use cases, six ovals, one Seller actor. What used to be one screen each — registering, logging in, editing the profile, posting a listing, browsing the seller's own listings, editing a listing, deleting a listing, reading the statistics, accepting an offer, declining an offer, countering, opening the chat, reading the reviews, replying to a review, flagging a review, reading notifications — is now a step or an alternative flow inside one of these six.

Tasks covered:

| Task | Use case | Task | Use case |
|---|---|---|---|
| 2.1 Seller registration | UC-C1 | 2.6 Seller profile | UC-C1 |
| 2.2 Seller login | UC-C1 | 2.7 Seller notifications | UC-C2 |
| 2.3 Create new listing | UC-S1 | 2.8 Seller stats | UC-S1 |
| 2.4 My listings | UC-S1 | 2.9 Review and feedback | UC-C4 |
| 2.5 Offer / request management | UC-C5, UC-C3 | — | — |

Shared use cases. `UC-C1` and `UC-C2` are played by all three actors. `UC-C3`, `UC-C4`, and `UC-C5` are played by the Buyer and the Seller. On the team diagram each shared use case is one oval with a line from every actor that takes part. This file writes the Seller view only; the Buyer view is in Jingren's part and the Admin view in Linfeng's part.

`UC-C4` is named from the buyer's goal because that is the name of the oval on the team diagram. The seller is the party being rated, so the seller's activities inside the same oval are reading the reviews received, replying to one, and flagging an inappropriate one.

**No relationships between the seller use cases.** 0 `<<extend>>`, 0 `<<include>>`, 0 generalization, matching the team diagram and `../CONVENTIONS.md` R1. Every variant that would otherwise need an `<<extend>>` is a branch of the basic flow or an alternative flow inside the same use case.

## 5. Detailed specifications

### UC-C1 Manage Account (Seller)

**Use Case:** Manage Account (Seller)

**Brief Description**

This use case describes how a person creates a seller account, opens a seller session with that account, changes the profile of the account, and closes the session. These four activities form one use case because they all act on one account record and they all depend on the same rules BR-1 to BR-5 and BR-15 to BR-17, extended for the seller by BR-30.

**Use-case Diagram**

`Seller -----> ( Manage Account )`

**Actor:** Seller. The person is a visitor before REGISTER or SIGN IN succeeds and a signed-in seller afterwards. The use case is shared with the Buyer and the Admin; on the team diagram the same oval has a line from each of the three actors.

**Preconditions**

The welcome screen of the seller portal can be opened.

For SIGN IN, the person has a seller account. For EDIT PROFILE and SIGN OUT, a seller session is already open.

**Postconditions**

After REGISTER, a seller account exists, the password is stored only as a hash (BR-4), the bio and the preferred meet-up locations are stored (BR-30), and the visitor is told that the account was created.

After SIGN IN, a seller session is open and the seller portal is shown. After SIGN OUT, the session is closed and the welcome screen is shown.

After EDIT PROFILE, the changed fields are stored and a new password is stored only as a hash.

On failure or on cancel, the stored account is unchanged, no session is opened, and no session is closed.

**Basic Flow**

1. The use case begins when a person chooses to enter the seller portal.
2. The system shows the welcome screen with the activities SIGN IN and REGISTER. When a seller session is already open, the system shows the seller portal instead and adds the activities EDIT PROFILE and SIGN OUT.
   {Select Activity}
3. While the person has an activity to perform
   3.1. If the REGISTER activity is selected
   3.1.1. The system displays the registration form.
   {Enter Registration Details}
   3.1.2. The visitor enters a username, full name, password, and confirm password, and may enter preferred meet-up locations and a seller bio.
   {Submit Registration}
   3.1.3. The visitor submits the form.
   3.1.4. The system checks BR-2, BR-3, BR-1, that the two passwords match, and BR-30 for the bio and the meet-up locations.
   3.1.5. The system creates the seller account, stores the password as a hash (BR-4), and stores the bio and the meet-up locations.
   3.1.6. The system tells the visitor that the seller account has been created. The flow of events continues at step 3.
   3.2. If the SIGN IN activity is selected
   3.2.1. The system displays the login form.
   {Enter Credentials}
   3.2.2. The seller enters a username and a password.
   {Submit Credentials}
   3.2.3. The seller submits the credentials.
   3.2.4. The system finds an active seller account with that username, checks the password against the stored hash (BR-4), checks that the account is a seller account (BR-5), and checks the account state (BR-15).
   3.2.5. The system opens a seller session and shows the seller portal. The flow of events continues at step 2.
   3.3. If the EDIT PROFILE activity is selected
   3.3.1. The system shows the current full name, bio, and preferred meet-up locations. The username is read-only, and the password is never shown.
   {Enter Profile Changes}
   3.3.2. The seller changes the full name, the password, the bio, the meet-up locations, or several of them. A password change includes the current password, the new password, and a confirmation.
   {Save Profile}
   3.3.3. The seller saves.
   3.3.4. The system checks BR-3 for a new full name, BR-16 for a new password, and BR-30 for the bio and the meet-up locations.
   3.3.5. The system stores the new values and, if a password was changed, the new hash (BR-4).
   3.3.6. The system confirms which fields were updated. The flow of events continues at step 3.
   3.4. If the SIGN OUT activity is selected
   3.4.1. The system asks the seller to confirm.
   3.4.2. On confirm, the system closes the session and shows the welcome screen. The flow of events continues at step 2.
4. The use case ends when the person leaves the seller portal.

**Alternative Flows**

**A1: Invalid Full Name** (exception)

At {Submit Registration} or {Save Profile} if the full name does not meet BR-3,

1. The system says that the full name cannot be empty and must be at most 80 characters.
2. The flow of events is resumed at {Enter Registration Details} or at {Enter Profile Changes}.

**A2: New Password Rejected** (exception)

At {Submit Registration} or {Save Profile} if the new password does not meet BR-1, or the confirmation differs from it,

1. The system says which password rule failed, or that the two passwords do not match.
2. The password fields are cleared.
3. The flow of events is resumed at {Enter Registration Details} or at {Enter Profile Changes}.

**A3: Username Rejected** (exception)

At {Submit Registration} if the username fails BR-2 or already belongs to a buyer, a seller, or an admin,

1. The system tells the visitor that the username cannot be used.
2. The flow of events is resumed at {Enter Registration Details}.

**A4: Unknown User or Wrong Password** (exception)

At {Submit Credentials} if no active account has that username, or the password does not match the stored hash,

1. The system says that the username or the password is incorrect. It does not say which one failed.
2. The flow of events is resumed at {Enter Credentials}.

**A5: Wrong Role** (exception)

At {Submit Credentials} if the username belongs to a buyer or to an admin,

1. The system says that this account cannot be used on the seller portal (BR-5).
2. The use case ends. No seller session is opened.

**A6: Deactivated Account** (exception)

At {Submit Credentials} if the account exists and is not active (BR-15),

1. The system says that the account is deactivated.
2. The use case ends. No seller session is opened.

**A7: Current Password Wrong** (exception)

At {Save Profile} if a new password was entered and the current password does not match the stored hash,

1. The system says that the current password is incorrect.
2. The password fields are cleared.
3. The flow of events is resumed at {Enter Profile Changes}.

**A8: Invalid Bio or Meet-up Location** (exception)

At {Submit Registration} or {Save Profile} if the bio is longer than 500 characters after trimming, or a chosen meet-up location is not a value of `MeetupLocation`,

1. The system says which field is wrong and which rule it breaks (BR-30).
2. The flow of events is resumed at {Enter Registration Details} or at {Enter Profile Changes}.

**A9: Nothing Changed** (variant)

At {Save Profile} if no field was changed,

1. The system says that there is nothing to update.
2. The flow of events is resumed at {Enter Profile Changes}.

**A10: Cancel the Activity** (variant)

At any point before {Submit Registration}, or between {Enter Credentials} and {Submit Credentials}, or between {Enter Profile Changes} and {Save Profile}, or at the confirmation of step 3.4.1,

1. The person cancels the activity.
2. The use case ends. Stored data is unchanged, no session is opened, and a session that was already open stays open.

### UC-C2 View Notifications (Seller)

**Use Case:** View Notifications (Seller)

**Brief Description**

This use case describes how a seller reads the notification board. The other use cases create the notifications; this use case does not create them. The board is where the seller learns that a listing was approved or rejected, that a new offer arrived, that a buyer answered or completed a deal, and that a review was submitted or moderated.

**Use-case Diagram**

`Seller -----> ( View Notifications )`

**Actor:** Seller. The use case is shared with the Buyer and the Admin; on the team diagram the same oval has a line from each of the three actors.

**Preconditions**

A seller session is open (UC-C1).

**Postconditions**

The notifications the seller marks as read are stored as read. Notification text and time are unchanged. No other stored data is changed.

**Basic Flow**

1. The use case begins when the seller opens the notification board.
2. The system shows this seller's notifications, newest first. Each row shows a category, a title, a message, a timestamp, and whether it has been read.
3. The categories are Offer, Chat, Listing, Rating, Account, and System.
   {Filter}
4. The seller may filter by category.
   {Open Notification}
5. The seller may open one notification, which jumps to the screen it belongs to: an Offer notification opens that row in UC-C5, a Chat notification opens that thread in UC-C3, a Listing notification opens that listing in UC-S1, and a Rating notification opens that review in UC-C4.
   {Mark Read}
6. The seller may mark one notification as read, or mark all of the visible ones as read.
7. The system stores the read flag.
8. The use case ends when the seller leaves the board.

The other use cases create these notifications for the seller:

| Category | Created by | When it is created |
|---|---|---|
| Offer | UC-B1, buyer part | A buyer stores a sale offer, a borrow request, or a claim on one of this seller's listings (Task 2.7, "new offer / request / claim received") |
| Offer | UC-C5, buyer part | A buyer accepts or declines this seller's counter, or withdraws a `Pending` or a `Countered` offer |
| Offer | UC-C5, buyer part | A buyer marks a sale or a giveaway deal complete |
| Chat | UC-C3, buyer part | A buyer sends a message in one of this seller's threads |
| Listing | UC-A1, admin part | A submission is approved; a submission is rejected, with the reason; a listing is edited; a listing is added on the seller's behalf; a listing is taken down, with the reason (BR-23) |
| Rating | UC-C4, buyer part | A buyer submits a review for one of this seller's finished deals |
| Rating | UC-A3, admin part | An administrator hides or restores a review of this seller, with the reason (BR-28) |
| Account | UC-A2, admin part | An administrator edits, deactivates, or reactivates the seller account |
| Account | UC-A1, admin part | An administrator deletes a listing of this seller permanently (BR-24) |
| System | any part | Any other announcement addressed to this seller |

A seller receives no `Submission` notification and no `Moderation` notification, because those reach an administrator only. An administrator receives no `Chat` and no `Reminder` notification.

**Alternative Flows**

**A1: No Notifications** (variant)

At step 2 if the seller has no notification,

1. The system shows an empty state.
2. The use case ends when the seller leaves the board.

**A2: Filter Has No Rows** (variant)

At {Filter} if the chosen category has no notification,

1. The system shows an empty filtered list.
2. The flow of events is resumed at {Filter}.

**A3: Target No Longer Exists** (exception)

At {Open Notification} if the record the notification points to no longer exists — a listing that was deleted permanently, or a deal whose listing was deleted,

1. The system says that the record is no longer in the system and marks the notification as read.
2. The flow of events is resumed at {Mark Read}. No new screen is opened.

**A4: Nothing Marked** (variant)

At {Mark Read} if the seller changes the selection and then leaves without marking anything,

1. The system leaves every read flag unchanged.
2. The flow of events is resumed at {Mark Read}.

### UC-C3 Chat (Seller)

**Use Case:** Chat (Seller)

**Brief Description**

This use case describes the private thread between one buyer and the seller of one listing, seen from the seller's side. The seller reads the history, sends text, searches that history, and can send a formal counter price or counter period inside the thread. The thread survives the listing.

**Use-case Diagram**

`Buyer -----> ( Chat ) <----- Seller`

**Actor:** Seller. The use case is shared with the Buyer, who reads and writes the same thread; the buyer side is in Jingren's part. On the team diagram the same oval has a line from both actors.

**Preconditions**

A seller session is open (UC-C1). The seller opened the thread from one of their own listings in UC-S1 or from a row in UC-C5.

**Postconditions**

The thread for this (buyer, listing) pair exists. Every message sent in this use case is stored with its sender and its time. A message is never deleted when the seller leaves the thread, and it is not deleted when the listing is removed.

**Basic Flow**

1. The use case begins when the seller chooses Chat on a listing or on a row of Offer / Request Management.
2. The system opens the thread for this buyer and this listing, or creates it when this is the first message (BR-11).
3. The system shows the full history, oldest first.
   {Compose}
4. The seller writes a message.
   {Send Message}
5. The seller sends the message.
6. The system checks BR-11, stores the message with its sender and time, and creates a Chat notification for the buyer.
7. While the seller wants to continue, the flow of events returns to {Compose}.
8. The use case ends when the seller leaves the thread. The history remains stored.

**Alternative Flows**

**A1: Search the History** (variant)

At {Compose} if the seller enters a keyword,

1. The system shows the messages in this thread whose text contains the keyword, ignoring case.
2. The seller may clear the keyword, and the system then shows the full history again.
3. The flow of events is resumed at {Compose}.

**A2: Formal Counter from the Thread** (variant)

At {Compose} if the seller chooses Counter, and the thread belongs to a `Pending` sale offer or a `Pending` borrow request,

1. If the listing type is Sell, the system runs the same checks and the same storage as step 6.3 of UC-C5 for a counter price.
2. If the listing type is Lend, the system runs the same checks and the same storage as step 6.3 of UC-C5 for a counter period.
3. If the listing type is Giveaway, the system says that a counter does not apply and that the seller should accept or decline the claim instead (BR-37).
4. On success, the counter is also shown as a message in this thread.
5. The flow of events is resumed at {Compose}.

**A3: Empty or Too Long** (exception)

At {Send Message} if the text does not meet BR-11,

1. The system asks for a message that is non-empty after trimming and at most 2000 characters.
2. The flow of events is resumed at {Compose}.

**A4: Listing Removed** (exception)

At {Compose} if the listing status is `Removed`,

1. The system still shows the history.
2. The system refuses new messages and new counters.
3. The use case ends when the seller leaves. The history remains stored.

**A5: Offer No Longer Pending** (exception)

At {Compose} if the seller chooses Counter but the offer is no longer `Pending` — the buyer withdrew it, or another accept already took the listing out of `Live`,

1. The system says which state the offer is in now and stores no counter.
2. The flow of events is resumed at {Compose}.

### UC-C4 Rate Seller (Seller)

**Use Case:** Rate Seller (Seller)

**Brief Description**

This use case describes what the seller does with the reviews received: read every rating and written review, reply to one, and flag an inappropriate one. The oval is named from the buyer's goal, because that is the name on the team diagram; the seller is the party being rated. A reply becomes a notification for the buyer who wrote the review. A flag becomes a moderation notification for the administrator. Neither action changes the rating, the review text, or the seller's average.

**Use-case Diagram**

`Buyer -----> ( Rate Seller ) <----- Seller`

**Actor:** Seller. The use case is shared with the Buyer, who submits the review; the buyer side is in Jingren's part. On the team diagram the same oval has a line from both actors.

**Preconditions**

A seller session is open (UC-C1). The seller has received at least one review (otherwise A1 applies).

**Postconditions**

After a reply, one reply is stored for this review, and a Rating notification is created for the buyer who wrote the review. The rating, the review text, and the seller's average are unchanged.

After a flag, one open flag with its reason is stored for this review, and a Moderation notification is created for the administrators. The review and the average are unchanged.

On failure or on cancel, no reply and no flag is stored.

**Basic Flow**

1. The use case begins when the seller opens the reviews and feedback screen.
2. The system loads every review received by this seller, newest first, and shows the buyer username, the item title, the rating from 1 to 5, the comment, the date, the hidden flag, and the seller reply when there is one.
   {Filter}
3. The seller may filter by rating score and by a date range, and the system keeps the reviews that match.
   {Select Review}
4. The seller selects one review.
5. The system shows the review in full with the finished deal it belongs to, the seller's reply when there is one, the flag state, and, for a hidden review, the reason it was hidden.
   {Review Action}
6. The system offers REPLY when the review has no reply, and FLAG when the review is visible and carries no open flag. A hidden review can be read but not flagged.
7. The seller chooses one of them.
   8.1. If REPLY is selected
   {Enter Reply}
   8.1.1. The system displays a reply field.
   8.1.2. The seller writes the reply.
   {Submit Reply}
   8.1.3. The seller submits the reply.
   8.1.4. The system checks BR-39 and that the review still has no reply.
   8.1.5. The system stores the reply and creates a Rating notification for the buyer who wrote the review.
   8.1.6. The system confirms that the reply was saved. The flow of events continues at step 5.
   8.2. If FLAG is selected
   {Enter Flag Reason}
   8.2.1. The system displays a reason field.
   8.2.2. The seller writes the reason.
   {Submit Flag}
   8.2.3. The seller submits the flag.
   8.2.4. The system checks BR-39, that the review is not hidden, and that this seller has no other open flag on this review.
   8.2.5. The system stores one flag with its reason and creates a Moderation notification for the administrators.
   8.2.6. The system confirms that the flag was sent. The flow of events continues at step 5.
9. The use case ends when the seller leaves the reviews and feedback screen.

A hiding or a restoring of a review is not part of this use case. It is performed by the administrator in UC-A3 and reaches the seller as a Rating notification (UC-C2).

**Alternative Flows**

**A1: No Review Yet** (variant)

At step 2 if the seller has received no review,

1. The system shows an empty state.
2. The use case ends when the seller leaves the screen.

**A2: No Match** (variant)

At {Filter} if no review matches the criteria,

1. The system shows an empty result with the criteria that were applied.
2. The flow of events is resumed at {Filter}.

**A3: Reply Invalid** (exception)

At {Submit Reply} if the reply is empty after trimming or longer than 1000 characters,

1. The system says that a reply is required and that it is at most 1000 characters (BR-39).
2. The flow of events is resumed at {Enter Reply}.

**A4: Reply Already Exists** (exception)

At {Submit Reply} if the review already has a reply — the seller replied in another window, or the action was submitted twice,

1. The system says that this review has already been answered and shows the stored reply.
2. The use case ends. No second reply is stored.

**A5: Flag Reason Invalid** (exception)

At {Submit Flag} if the reason is empty after trimming or longer than 500 characters,

1. The system says that a written reason is required and that it is at most 500 characters (BR-39).
2. The flow of events is resumed at {Enter Flag Reason}.

**A6: Review Already Flagged** (exception)

At {Review Action} or {Submit Flag} if this seller already has an open flag on this review,

1. The system says that this review is already flagged and awaiting moderation.
2. The flow of events is resumed at {Review Action}.

**A7: Review Hidden** (exception)

At {Review Action} if the review is hidden by an administrator,

1. The system says that this review has already been hidden and that no flag applies.
2. The flow of events is resumed at {Select Review}.

**A8: Cancel the Activity** (variant)

At any point before {Submit Reply} or before {Submit Flag},

1. The seller cancels.
2. The flow of events is resumed at {Select Review}. Nothing is stored.

### UC-C5 Fulfil Deal (Seller)

**Use Case:** Fulfil Deal (Seller)

**Brief Description**

This use case is shared by the Buyer and the Seller, and this section writes the Seller view. It describes what the seller does after UC-B1 has stored an offer, a borrow request, or a claim on one of the seller's listings: the seller accepts it, declines it, counters it, or opens the linked chat, and the deal then moves through its lifetime until it reaches a terminal status. The seller's other actions in that lifetime are reading the notifications that the buyer's return, completion, or withdrawal produces.

The buyer's side of the same use case — answering a counter, withdrawing, returning the item, and marking the deal complete — is written by Jingren as `Fulfil Deal (Buyer)`. Both views use the status model in Section 3, so the two halves cannot contradict each other.

**Use-case Diagram**

`Buyer -----> ( Fulfil Deal ) <----- Seller`

**Actor:** Seller. The Buyer takes part in the same use case and writes the other view. The system performs the `Reserved` to `Lent` transition at the borrow start time.

**Preconditions**

A seller session is open (UC-C1). At least one of the following holds:

- this seller has a `Pending` or `Countered` offer, request, or claim on one of their listings;
- this seller has a deal in progress (otherwise A1 applies).

**Postconditions**

After an accept, the offer is `Accepted`, a deal with status `InProgress` exists, the listing is `Reserved` — or `Lent` when the type is Lend and the requested start has already passed — and the buyer is notified.

After a decline of a sale or lend offer, the offer is `Declined` and the listing stays `Live`. After a decline of a giveaway claim, the offer is `Declined` and the listing returns to `Live`.

After a counter, the offer is `Countered` with the counter value stored, and the listing stays `Live`.

After the borrow start time, a `Reserved` lend listing is `Lent`, without either actor doing anything.

After the buyer returns the item or the due time passes, the deal is `Returned` and the listing is `Live` again. After the buyer marks the deal complete, the deal is `Completed` and the listing is `Sold` or `Given`.

On failure, on cancel, or on an action that does not apply, the stored offer, deal, and listing are unchanged.

**Basic Flow**

1. The use case begins when the seller opens Offer / Request Management.
   {View Offers}
2. The system loads every `Pending` or `Countered` offer, request, and claim on this seller's listings, and every deal of this seller with status `InProgress`. For each row it shows the listing title, the listing type, the buyer username, the price or the proposed period, the status of the request or the deal, and the time it was stored.
   {Select Row}
3. The seller selects one row.
   {Deal Action}
4. The system offers only the actions that the row allows (BR-37, BR-38, Section 3):
    - ACCEPT, DECLINE, COUNTER, and OPEN CHAT for a `Pending` sale offer or borrow request
    - ACCEPT, DECLINE, and OPEN CHAT for a `Pending` giveaway claim; COUNTER is not offered
    - OPEN CHAT for a `Countered` offer, which is waiting for the buyer
    - OPEN CHAT for an `InProgress` deal
5. The seller chooses one action.
   6.1. If ACCEPT is selected
   {Confirm Accept}
   6.1.1. The system asks the seller to confirm the acceptance.
   6.1.2. The seller confirms.
   6.1.3. The system checks, as one atomic step, that the listing is still `Live` and the offer is still `Pending` (BR-38).
   6.1.4. The system sets the offer to `Accepted` and creates a deal with status `InProgress`.
   6.1.5. The system sets the listing to `Reserved`. When the type is Lend and the proposed start has already passed, the system sets the listing to `Lent` instead.
   6.1.6. The system creates an Offer notification for the buyer.
   6.1.7. The system confirms the acceptance and refreshes the row. The flow of events continues at step 4.
   6.2. If DECLINE is selected
   {Confirm Decline}
   6.2.1. The system asks the seller to confirm the decline.
   6.2.2. The seller confirms.
   6.2.3. The system checks that the listing is still `Live` and the offer is still `Pending`.
   6.2.4. The system sets the offer to `Declined`. When the type is Giveaway, the system sets the listing back to `Live` (BR-10).
   6.2.5. The system creates an Offer notification for the buyer.
   6.2.6. The system confirms the decline and refreshes the row. The flow of events continues at step 4.
   6.3. If COUNTER is selected
   {Enter Counter}
   6.3.1. For a Sell listing, the system displays a counter-price field. For a Lend listing, it displays a counter-period field.
   6.3.2. The seller enters the counter price or the counter period.
   6.3.3. The seller confirms. The system checks that the offer is still `Pending`, that the listing is still `Live`, and that the counter meets BR-14 or BR-8 (BR-37).
   6.3.4. The system sets the offer to `Countered` and stores the counter value. The listing stays `Live`.
   6.3.5. The system creates an Offer notification for the buyer.
   6.3.6. The system confirms the counter and refreshes the row. The flow of events continues at step 4.
   6.4. If OPEN CHAT is selected
   6.4.1. The system continues at step 1 of UC-C3 for the thread of this buyer and this listing.
7. Without either actor acting, the system sets a `Reserved` lend listing to `Lent` when the proposed start time is reached, and creates a Reminder notification for the seller.
8. When the buyer performs a return, a completion, or a withdrawal in the Buyer view of this same use case, the system updates the deal and the listing as Section 3 states and creates the notifications listed in the UC-C2 table. The seller reads them in UC-C2. No seller action is required for those transitions.
9. The use case ends when the seller leaves Offer / Request Management.

**Alternative Flows**

**A1: No Offer and No Deal** (variant)

At {View Offers} if the seller has no `Pending` or `Countered` offer and no `InProgress` deal,

1. The system shows an empty state and says that nothing is waiting for an answer.
2. The use case ends when the seller leaves the screen.

**A2: Row No Longer Actionable** (exception)

At {Deal Action} or inside 6.1 to 6.3 if the row changed after it was loaded — the buyer withdrew, another buyer's request was accepted first, the buyer accepted or declined the seller's counter in another window, the administrator removed the listing (BR-23), or the due time passed and the system already returned the item,

1. The system says which of these applies and that no change is stored by the action the seller chose.
2. The system refreshes the row.
3. The flow of events is resumed at {Select Row}.

**A3: Listing No Longer Live** (exception)

At {Confirm Accept} if the listing is not `Live` any more — it was taken down, or a borrow is in progress, or the seller already accepted another request on it,

1. The system says that the item is no longer available for this request (BR-38).
2. The use case ends for this row. No deal is created.
3. The flow of events is resumed at {Select Row}.

**A4: Invalid Counter Price** (exception)

At {Enter Counter} if the counter price does not meet BR-14,

1. The system says that the counter must be a positive HKD amount with at most two decimal places.
2. The flow of events is resumed at {Enter Counter}.

**A5: Invalid Counter Period** (exception)

At {Enter Counter} if the counter period does not meet BR-8 — the end is not after the start, the length is under 5 seconds, or it is longer than the lending duration on the listing,

1. The system says that the period is invalid, that the testing minimum is 5 seconds, and that the period cannot exceed the lending duration.
2. The flow of events is resumed at {Enter Counter}.

**A6: Counter Not Applicable** (exception)

At {Enter Counter} if the request is a giveaway claim,

1. The system says that a claim cannot be countered and offers ACCEPT and DECLINE instead (BR-37).
2. The flow of events is resumed at {Deal Action}.

**A7: Decline Does Not Apply** (exception)

At {Deal Action} if DECLINE is chosen for an offer that is already `Countered`,

1. The system says that a countered offer is waiting for the buyer and cannot be declined by the seller.
2. The flow of events is resumed at {Deal Action}.

**A8: Cancel a Confirmation** (variant)

At the confirmation inside 6.1.1, 6.2.1, or at the confirmation inside 6.3,

1. The seller cancels the confirmation.
2. The flow of events is resumed at {Deal Action}. Stored data is unchanged.

**A9: Cancel the Activity** (variant)

At any point before 6.1.2, 6.2.2, or 6.3.3,

1. The seller cancels the activity.
2. The flow of events is resumed at {Select Row}. Nothing is stored.

The buyer's actions in this use case — answering a counter, withdrawing, returning the item, marking the deal complete, and reading the deal history — are not specified here. They are the Buyer view in Jingren's part, reachable from the same oval.

### UC-S1 Provide Item

**Use Case:** Provide Item

**Brief Description**

This use case describes how a seller puts an item on the market and keeps it on the market: create a new listing of type Sell, Lend, or Giveaway; browse the seller's own listings in every status and edit, delete, or resubmit one; and read the statistics of the seller's portfolio. The use case ends when the item is listed and maintained and the seller has seen its record. Answering a request that arrives on that listing is `UC-C5 Fulfil Deal`, not this use case.

The extension points are {Select Activity}, {Select Listing Type}, {Enter Listing Details}, {Submit Listing}, {Filter Listings}, {Select Listing}, {Listing Action}, {Enter Listing Changes}, {Confirm Edit}, and {Confirm Delete}. They are one flow because they share one trigger (the seller's wish to put an item on the market or to keep it there) and one end state (the listing's fields or status have changed, or a listing has been removed, or the seller has read its statistics).

**Use-case Diagram**

`Seller -----> ( Provide Item )`

**Actor:** Seller. Only the seller takes part. The administrator reviews the submission in UC-A1 and receives a Submission notification; a buyer sees the listing only after approval. Neither of them is an actor here, because neither performs a step.

**Preconditions**

A seller session is open (UC-C1).

For the MAINTAIN activity and the VIEW STATS activity, the seller has at least one listing (otherwise A1 applies).

**Postconditions**

After CREATE, exactly one listing exists under this seller with status `PendingReview`, its photos are stored in order, and a `Submission` notification is created for the administrators.

After an edit of a listing in a status other than `Rejected`, the new field values are stored and the status is unchanged. After an edit of a `Rejected` listing, the status becomes `PendingReview` (BR-35) and a new `Submission` notification is created.

After a deletion, the listing and its photos no longer exist, and nothing else is changed (BR-36).

After VIEW STATS, no stored data is changed.

On failure, on cancel, or on an action that does not apply, the stored listing is unchanged.

**Basic Flow**

1. The use case begins when the seller chooses to provide an item.
2. The system offers the activities CREATE, MAINTAIN, and VIEW STATS.
   {Select Activity}
3. While the seller has an activity to perform
   3.1. If the CREATE activity is selected
   3.1.1. The system displays the new-listing form and requires the seller to choose the listing type first.
   {Select Listing Type}
   3.1.2. The seller selects Sell, Lend, or Giveaway.
   3.1.3. The system adapts the form: a price is required only for Sell, a lending duration is required only for Lend, and photos are optional up to six in every type.
   {Enter Listing Details}
   3.1.4. The seller enters the item name, the category, the condition, the description, the meet-up location, and up to six photos, plus the price or the lending duration as the type requires.
   {Submit Listing}
   3.1.5. The seller submits the listing.
   3.1.6. The system checks the seller's role at the API layer and checks BR-31, BR-32, and BR-33.
   3.1.7. The system stores the listing with status `PendingReview`.
   3.1.8. The system creates a `Submission` notification for the administrators.
   3.1.9. The system confirms to the seller that the listing was submitted and is pending review. The flow of events continues at step 3.
   3.2. If the MAINTAIN activity is selected
   3.2.1. The system loads every listing of this seller in every status, newest first, and shows the title, the category, the listing type, the status, the price or the lending duration, the posted date, and the view count.
   {Filter Listings}
   3.2.2. The seller may filter by status, by listing type, by category, and by a keyword, and the system keeps the listings that match.
   {Select Listing}
   3.2.3. The seller selects one listing.
   3.2.4. The system shows every field of the listing, every photo, the view count, the offers and the deals that the listing has carried with their statuses, and, when the status is `Rejected`, the stored rejection reason.
   {Listing Action}
   3.2.5. The system offers the actions the status allows (BR-34, BR-36): EDIT LISTING in every status, and DELETE LISTING only when the listing carries no `Deal`, no `Accepted` offer, and no `Pending` or `Countered` offer.
   3.2.6. The seller chooses one action.
   3.2.7. If EDIT LISTING is selected
   {Enter Listing Changes}
   3.2.7.1. The system displays the listing form filled with the current values.
   3.2.7.2. The seller changes any field, including the listing type, the photos, the price, and the lending duration.
   {Confirm Edit}
   3.2.7.3. The system checks the fields against BR-31, BR-32, and BR-33, and checks BR-34. When the listing carries a `Pending` or a `Countered` offer, the system asks the seller to confirm that the affected buyers will be notified.
   3.2.7.4. The seller confirms.
   3.2.7.5. The system stores the new values. When the previous status was `Rejected`, the system sets the status to `PendingReview` and creates a new `Submission` notification (BR-35). In every other status the status is unchanged.
   3.2.7.6. When the listing was `Live` and carries `Pending` or `Countered` offers, the system creates an Offer notification for each affected buyer that names the fields that changed.
   3.2.7.7. The system confirms the change and refreshes the row. The flow of events continues at step 4.
   3.2.8. If DELETE LISTING is selected
   {Confirm Delete}
   3.2.8.1. The system warns that the deletion is permanent, states what will be removed, and asks the seller to type the listing title to confirm.
   3.2.8.2. The seller types the title and confirms.
   3.2.8.3. The system checks that the typed title matches the listing title exactly and that BR-36 still holds.
   3.2.8.4. The system removes the listing and its photos.
   3.2.8.5. The system confirms the deletion and removes the row. The flow of events continues at step 3.
   3.3. If the VIEW STATS activity is selected
   3.3.1. The system loads the seller's statistics per BR-40 and shows the number of views, the number of offers received, the number of completed deals, and the average rating.
   3.3.2. The system shows a bar chart of one of these metrics over the chosen period and a pie chart of the distribution of the seller's listings by status, as Task 2.8 asks.
   3.3.3. The seller may choose a period — the last 7 days, the last 30 days, or all time — and the system recalculates every number and both charts.
   3.3.4. The flow of events continues at step 3.
4. The use case ends when the seller leaves the listing screen.

**Alternative Flows**

**A1: Nothing to Maintain** (variant)

At {Select Activity} if the seller has no listing,

1. The system shows an empty state for MAINTAIN and for VIEW STATS, and still offers CREATE.
2. The flow of events is resumed at {Select Activity}.

**A2: No Match** (variant)

At {Filter Listings} if no listing matches the criteria,

1. The system shows an empty result with the criteria that were applied.
2. The flow of events is resumed at {Filter Listings}.

**A3: Listing Type Missing** (exception)

At {Select Listing Type} if the seller does not choose a valid listing type,

1. The system says that a listing type is required.
2. The flow of events is resumed at {Select Listing Type}.

**A4: Invalid Listing Field** (exception)

At {Submit Listing} or {Confirm Edit} if a field breaks its rule — the item name is empty or longer than 100 characters, the category or the condition is not in the predefined list, the description is empty or longer than 2000 characters, the meet-up location is not in the predefined list, or the field set does not match the type (BR-31) —

1. The system says which field is wrong and which rule it breaks.
2. The flow of events is resumed at {Enter Listing Details} or at {Enter Listing Changes}.

**A5: Too Many Photos** (exception)

At {Enter Listing Details} or {Enter Listing Changes} if the seller attaches more than six photos,

1. The system rejects the extra photos and says that a listing carries at most six (BR-32).
2. The flow of events is resumed at {Enter Listing Details} or at {Enter Listing Changes}.

**A6: Invalid Price** (exception)

At {Submit Listing} or {Confirm Edit} if the type is Sell and the price does not meet BR-14,

1. The system says that the price must be a positive HKD amount with at most two decimal places.
2. The flow of events is resumed at {Enter Listing Details} or at {Enter Listing Changes}.

**A7: Invalid Lending Duration** (exception)

At {Submit Listing} or {Confirm Edit} if the type is Lend and the duration is under 5 seconds or longer than 90 days (BR-33),

1. The system says that the lending duration must be at least 5 seconds and at most 90 days.
2. The flow of events is resumed at {Enter Listing Details} or at {Enter Listing Changes}.

**A8: Edit Not Allowed** (exception)

At {Listing Action} or {Confirm Edit} if the listing is `Reserved`, `Sold`, `Lent`, or `Given` (BR-34),

1. The system says which status the listing is in and that it can no longer be edited.
2. The flow of events is resumed at {Listing Action}. Stored data is unchanged.

**A9: Typed Title Mismatch** (exception)

At {Confirm Delete} if the typed title differs from the listing title,

1. The system says that the title does not match and clears the field.
2. The flow of events is resumed at {Confirm Delete}.

**A10: Deletion Refused** (exception)

At {Listing Action} or {Confirm Delete} if the listing carries a `Deal`, an `Accepted` offer, or a `Pending` or `Countered` offer (BR-36),

1. The system says which of these blocks the deletion and that the trading record must be kept.
2. Nothing is deleted.
3. The flow of events is resumed at {Listing Action}.

**A11: Cancel a Confirmation** (variant)

At the confirmation inside 3.2.7.3, or inside 3.2.8.1, or when the seller cancels an unsaved form in 3.1 or 3.2.7,

1. The seller cancels.
2. The flow of events is resumed at {Select Activity}. Nothing is stored.

**A12: Cancel the Activity** (variant)

At any point before 3.1.5, 3.2.7.4, or 3.2.8.2,

1. The seller leaves the activity.
2. The flow of events is resumed at {Select Activity}. Stored data is unchanged.

## 6. Notes for merging

1. Use Style 1 with the same extra headings (Actor, Preconditions, Postconditions) and no subflows.
2. Password, username, full name, secret storage, and role checks are BR-1, BR-2, BR-3, BR-4, and BR-5, exactly as in Jingren's part. A seller profile adds BR-30; a listing adds BR-31 to BR-33; a counter adds BR-37; an accept adds BR-38; a reply and a flag add BR-39; the statistics add BR-40.
3. Keep the identifiers exactly as they are on the diagram: `UC-C1`, `UC-C2`, `UC-C3`, `UC-C4`, `UC-C5`, `UC-S1`, `UC-B1`, `UC-A1`, `UC-A2`, `UC-A3`. The seller file writes the Seller view of the shared ovals and the whole of `UC-S1`.
4. There is no extension table and no `<<extend>>` to match. The contract between the three parts is the 10 ovals plus the business rules and the status model. Do not invent a seventh seller oval; a new variant belongs in an alternative flow of one of the six.
5. `UC-C5 Fulfil Deal` is written twice: `Fulfil Deal (Buyer)` in Jingren's part and `Fulfil Deal (Seller)` here. Section 3 is the shared status model, so neither view may add a status. The seller accepts, declines, counters, and opens the chat; the buyer answers a counter, withdraws, returns, and completes. `UC-S1 Provide Item` stops at the moment the item is listed and maintained; it does not contain the answer to a request.
6. **Jingren's UC-C5 brief description says the seller "confirms the handover".** Section 3.1 of his file has no seller-driven transition for it, and Task 2.5 does not ask for one. This file therefore has no handover-confirmation step; the handover is recorded by the buyer's mark-complete, which is the buyer's action. Either the phrase in Jingren's brief description is dropped, or the group adds a `Reserved` transition to Section 3 first. This must be settled before the PDF is built.
7. **A buyer storing an offer must notify the seller.** Task 2.7 requires a "new offer / request / claim received" notification, but Jingren's UC-B1 does not create one, and his UC-C2 table has no row for it. The UC-C2 table of this file assumes UC-B1 creates it. Jingren's UC-B1 step 13 needs one extra step, "creates an Offer notification for the seller".
8. **The category of "buyer marked a deal complete" needs a decision.** `NotificationCategory` has no `Deal` value. This file places it under `Offer`. Jingren's UC-C2 table should use the same category, or the group adds a `Deal` value to the enumeration and to Figure 1.
9. **A seller may not mark a listing as sold directly.** The Project Brief's opening paragraph mentions "mark as sold", but Task 2.4 asks only for edit and delete, and Section 3.1 reaches `Sold` only through a completed deal. This file follows Task 2.4 and the status model. A direct seller-side mark-sold would be a fourth activity of `UC-S1`, not a new oval, and it would need a new row in Section 3.1.
10. **`Review` needs a reply and a flag in Figure 1.** Task 2.9 requires both. Linfeng's file adds only the hidden flag. Section 6 of this file states the finding; Jingren owns the figure.
11. **`Listing.viewCount` must appear in Figure 1.** BR-7 and BR-40 both need it.
12. **The admin part's Section 5 row 5 is answered.** Editing a `Rejected` listing returns it to `PendingReview` and creates a new `Submission` notification (BR-35). Linfeng's UC-A1 therefore needs no change: the resubmitted listing reappears in the queue at step 2 of his basic flow.

## 7. Consistency check of the two diagrams

This section records what Wai Kin checked. It is a list of findings; it does not edit the other members' files.

### 7.1 Use-case diagram (`Linfeng/use-case-diagram.drawio`)

| # | Check | Result |
|---|---|---|
| 1 | Page 1 shows exactly 3 actors | **Pass** (Buyer, Seller, Admin) |
| 2 | Page 1 shows exactly 10 ovals | **Pass** (C1-C5, B1, S1, A1-A3) |
| 3 | No line joins any two ovals | **Pass** (0 generalization, 0 include, 0 extend) |
| 4 | Every actor association is an Association 3 arrow pointing at the oval | **Pass** |
| 5 | No Time actor appears | **Pass** |
| 6 | Seller use cases match this file's headings | **Pass** (UC-C1, UC-C2, UC-C3, UC-C4, UC-C5, UC-S1) |
| 7 | The 5 shared ovals have a line from both Buyer and Seller, and `UC-C1`/`UC-C2` also from Admin | **Pass** |
| 8 | `use-case-diagram.png` is a fresh export of the committed `.drawio` | **Pass** |
| 9 | The seller fragment does not show `UC-B1`, `UC-A1`, `UC-A2`, or `UC-A3` | **Pass** |

### 7.2 Class diagram (`Jingren/class-diagram.svg`)

| # | Check | Result |
|---|---|---|
| 1 | `Seller` carries `bio`, `preferredMeetup`, and the derived `/averageRating` | **Pass** |
| 2 | `Listing` carries `lendingDuration`, `status`, and `viewCount` (BR-7, BR-40) | **Pass** |
| 3 | `SaleOffer` carries a counter price and `BorrowRequest` a counter period; `Claim` carries neither (BR-37) | **Pass** |
| 4 | `Photo` multiplicity is `0..6` on the `Listing` side (BR-32) | **Pass** |
| 5 | `Seller 1 — 0..* Listing` exists with the name `posts` | **Pass** |
| 6 | `Review` carries a reply and a flag with a reason (BR-39, Task 2.9) | **Fail** — `Review` has `sellerReply`, `hidden`, and `hide()` (which correctly handles the Admin's Task 3.8). But it is missing the seller's action: `isFlagged`, `flagReason`, and `flag(reason)`. |
| 7 | `NotificationCategory` includes `Submission` and `Moderation` (Linfeng Section 2.3) | **Fail** — The enum on the diagram only shows Offer, Chat, Reminder, Listing, Rating, Account, System. |
| 8 | `Deal` and `Review` keep the party usernames (Linfeng BR-27) | **Fail** — The diagram uses associations to `User`, which does not guarantee the username is kept if an account is hard-deleted. |
| 9 | Deciding administrator and time recorded on `Listing`, `Review`, and `ListingReport` (Linfeng Section 5) | **Fail** — Missing from the diagram. |

**Action items for the group based on these checks:**
- Jingren needs to add `Submission` and `Moderation` to `NotificationCategory`.
- Jingren needs to add `flagReason: String [0..1]` to `Review`, and `+flag(reason)` to the methods.
- Jingren needs to add `decidedByAdminId: String` and `decisionTime: DateTime` to `Listing`, `Review`, and `ListingReport`.
- Jingren should add a note or attributes to `Deal` and `Review` to store the `buyerUsername` and `sellerUsername` explicitly so they survive account deletion (as per Linfeng's BR-27).