# HKUST Marketplace

## Activity 1 — Task 1 Requirements Analysis

**Buyer use case specifications and domain class diagram**

| | |
|---|---|
| Course | COMP 3111 |
| System | HKUST Marketplace |
| Author of this part | Jingren |
| Date | 25 October 2026 |
| Specification style | Style 1, no subflows |

This file is Jingren's part of the group submission.

- Buyer use case specifications: Jingren
- Domain class diagram for the whole system: Jingren
- Admin use cases, and the team use case diagram: Linfeng
- Seller use cases, and a consistency check of both diagrams: Wai Kin

The team use case diagram is `activity1/Linfeng/use-case-diagram.drawio`. It has 10 use cases, and 6 of them take part for the Buyer: `UC-C1 Manage Account`, `UC-C2 View Notifications`, `UC-C3 Chat`, `UC-C4 Rate Seller`, `UC-C5 Fulfil Deal`, and `UC-B1 Acquire Item`. This file specifies exactly those 6, under the same identifiers. The other 4 — `UC-S1 Provide Item` and `UC-A1`, `UC-A2`, `UC-A3` — are specified by the other two members.

Seller and admin behaviour is included in the class diagram so the three parts name the same concepts. The steps of those use cases are written by the other members.

The one-paragraph project brief mentions favourites and following sellers. The detailed task list (Task 1.1 to Task 1.10) does not. Those two ideas are out of scope.

## 1. Style used by the whole group

Style 1 from the course handout. A specification has a basic flow and alternative flows. Extension points are written in `{braces}`. There is no Subflows section.

Every specification in this project also has Actor, Preconditions, and Postconditions, so the three members describe use cases the same way. Alternative flows are marked **variant** (a normal choice or a different success path) or **exception** (a rejection or a failure).

Search, filter, and sort are steps of Acquire Item. They are not separate use cases.

The six buyer use cases are business goals, not screens. Registering, signing in, editing the profile, and signing out are four activities of `Manage Account`. Browsing, viewing the details, and making the offer, the borrow request, or the claim are the steps of `Acquire Item`, which ends as soon as the request is stored. Answering a counter, withdrawing, confirming the handover, returning the item, and reading the deal history are the steps of `Fulfil Deal`, which starts from that stored request. They all use the Activity pattern of the course handout (`While the actor has an activity to perform` / `If the CREATE activity is selected`). That is why there is no `<<extend>>` and no `<<include>>` between them: the variants live inside one flow, not between two ovals.

The line between `Acquire Item` and `Fulfil Deal` follows the rule in `../CONVENTIONS.md` R3. `Acquire Item` has its own trigger (the buyer wants an item) and its own end state (a `Pending` offer, request, or claim exists). `Fulfil Deal` has a different trigger (the two sides now have to agree and hand over) and a different end state (the deal reaches a terminal status). Neither one is a step of the other, and neither can be finished by the other. A sub-task that is simply performed by some buyers and not by others — borrow instead of buy, withdraw instead of return — is a branch, not a separate oval.

## 2. Business rules

These rules are part of the buyer specifications. Seller and admin specifications should use the same rules.

**BR-1 Password.** A password is accepted only when all of the following hold:

- length at least 8
- at least one English uppercase letter (`A–Z`)
- at least one English lowercase letter (`a–z`)
- at least one digit (`0–9`)
- at least one character from `! @ # $ % ^ & * ( ) - _ = + [ ] { } ; : , . ?`

**BR-2 Username.** Length 3 to 30. The first character is a letter. The rest are letters, digits, or underscore. Comparison is case-insensitive. The username is unique across buyers, sellers, and admins.

**BR-3 Full name.** After trimming spaces, length is 1 to 80.

**BR-4 Secrets.** The password is stored only as a hash. The system never stores or displays the plaintext password.

**BR-5 Role.** A buyer session cannot be opened with a seller or admin account. The same check applies in the other direction in the seller and admin specifications.

**BR-6 What buyers can browse.** The public browse list contains only listings whose status is Live.

**BR-7 View count.** The view count increases by one every time a listing detail screen is opened.

**BR-8 Borrow length.** The requested end is after the requested start. The length is at least 5 seconds (the testing minimum stated in the requirements). The length is not longer than the lending duration on the listing.

**BR-9 One open offer.** A buyer has at most one offer on a listing in status Pending or Countered. Accepted, Declined, and Withdrawn offers do not block a later offer.

**BR-10 First claim wins.** Storing a giveaway claim is atomic. If the listing is Live, the first claim is stored and the listing becomes Reserved. Any later claim is rejected. The seller may still accept or decline that one claim. A decline returns the listing to Live.

**BR-11 Chat.** There is one chat thread for each pair (buyer, listing). Messages are kept. Either participant can search that thread. A message is non-empty after trimming and at most 2000 characters.

**BR-12 Review.** A completed deal has at most one review. The rating is an integer from 1 to 5. The comment is non-empty after trimming and at most 1000 characters. Hidden reviews are excluded from the seller's average rating.

**BR-13 Report.** A buyer has at most one open report on a listing. The reason is non-empty after trimming and at most 500 characters.

**BR-14 Price.** Currency is HKD. A sale price is greater than 0 and has at most two decimal places.

**BR-15 Account state.** A deactivated account cannot log in.

**BR-16 Profile edit.** A buyer can change full name and password only. A password change requires the current password, a new password that meets BR-1, and a matching confirmation.

**BR-17 Save failure.** If a save fails, the system shows an error, does not claim success, and leaves stored data unchanged.

## 3. Status model

The class diagram uses these statuses. Seller and admin specifications should use the same transitions.

### 3.1 Listing status

| From | Event | To |
|---|---|---|
| PendingReview | Admin approves | Live |
| PendingReview | Admin rejects, with a reason | Rejected |
| Live | A sale offer or a borrow request is accepted | Reserved |
| Live | The first giveaway claim is stored | Reserved |
| Reserved | The accepted borrow reaches its start time | Lent |
| Reserved | The buyer marks a sale complete | Sold |
| Reserved | The buyer marks a giveaway complete | Given |
| Reserved | The seller declines before completion | Live |
| Lent | The buyer returns the item, or the due time passes | Live |
| Live, Reserved, or Lent | Admin removes the listing, with a reason | Removed |

Rejected and Removed listings are not shown in Browse Marketplace. A listing returns to Live after a borrow is returned, so the seller can lend it again. Sold and Given stay as the historical result of that listing.

### 3.2 Offer status

Pending, Countered, Accepted, Declined, Withdrawn.

A seller counter sets Countered. The buyer accepts that counter (the offer becomes Accepted and a deal is created) or declines it. The buyer can withdraw a Pending or Countered offer.

A seller counter leaves the listing Live, because a counter is not an acceptance. The listing moves to Reserved only when the offer or the borrow request is accepted (Section 3.1). Only a giveaway claim reserves the listing at the moment it is stored (BR-10), and claims cannot be countered.

When an administrator removes a listing (Section 3.1), every Pending or Countered offer on it becomes Declined. This is the only transition into Declined that neither the buyer nor the seller performs.

### 3.3 Deal status and history outcome

| Situation | Deal status | History type | Outcome |
|---|---|---|---|
| Sale accepted, not yet marked complete | InProgress | not yet in history | — |
| Buyer marks the sale complete | Completed | Bought | Completed |
| Borrow in progress | InProgress | not yet in history | — |
| Buyer returns, or the due time passes | Returned | Borrowed | Returned |
| Giveaway accepted, not yet marked complete | InProgress | not yet in history | — |
| Buyer marks the giveaway complete | Completed | Received | Completed |
| Declined after a deal was opened, or removed by admin | Cancelled | the type of that deal | Cancelled |

Declined or withdrawn offers never become deals and do not appear in Deal History. They remain visible in My Deals.

## 4. Use case index

| ID | Use case in this file | Ovals | Task |
|---|---|---|---|
| UC-C1 | Manage Account (Buyer) | 1 | 1.1, 1.2, 1.6 |
| UC-C2 | View Notifications (Buyer) | 1 | 1.7 |
| UC-C3 | Chat (Buyer) | 1 | Project Brief |
| UC-C4 | Rate Seller (Buyer) | 1 | 1.9 |
| UC-C5 | Fulfil Deal (Buyer) | 1 | 1.5, 1.8 |
| UC-B1 | Acquire Item | 1 | 1.3, 1.4 |

Six use cases, six ovals, one Buyer actor. What used to be one screen each — registering, logging in, editing the profile, browsing, viewing the details, making an offer, requesting a borrow, claiming a giveaway, answering a counter, returning an item, managing the deals, reading the history, reporting a listing — is now a step or an alternative flow inside one of these six.

Tasks covered:

| Task | Use case | Task | Use case |
|---|---|---|---|
| 1.1 Buyer registration | UC-C1 | 1.6 Buyer profile | UC-C1 |
| 1.2 Buyer login | UC-C1 | 1.7 Buyer notifications | UC-C2 |
| 1.3 Browse marketplace | UC-B1 | 1.8 Deal history | UC-C5 |
| 1.4 Offer, borrow, or claim | UC-B1 | 1.9 Rate sellers | UC-C4 |
| 1.5 My deals | UC-C5 | Chat (Brief) | UC-C3 |

Favourites and following sellers (Brief, no numbered task) are out of scope. The auto-return of an expired borrow and the due reminders are system steps inside UC-C5 and UC-C2, not a use case.

Shared use cases. `UC-C1` and `UC-C2` are played by all three actors. `UC-C3`, `UC-C4`, and `UC-C5` are played by the Buyer and the Seller. On the team diagram each shared use case is one oval with a line from every actor that takes part. This file writes the Buyer view only; the Seller view is in Wai Kin's part and the Admin view in Linfeng's part.

**No relationships between the buyer use cases.** 0 `<<extend>>`, 0 `<<include>>`, 0 generalization, matching the team diagram and `../CONVENTIONS.md` R1. Every variant that would otherwise need an `<<extend>>` is a branch of the basic flow or an alternative flow inside the same use case.

## 5. Detailed specifications

### UC-C1 Manage Account (Buyer)

**Use Case:** Manage Account (Buyer)

**Brief Description**

This use case describes how a person creates a buyer account, opens a buyer session with that account, changes the profile of the account, and closes the session. These four activities form one use case because they all act on one account record and they all depend on the same rules BR-1 to BR-5 and BR-15 to BR-17.

**Use-case Diagram**

`Buyer -----> ( Manage Account )`

**Actor:** Buyer. The person is a visitor before REGISTER or SIGN IN succeeds and a signed-in buyer afterwards. The use case is shared with the Seller and the Admin; on the team diagram the same oval has a line from each of the three actors.

**Preconditions**

The welcome screen of the buyer portal can be opened.

For SIGN IN, the person has a buyer account. For EDIT PROFILE and SIGN OUT, a buyer session is already open.

**Postconditions**

After REGISTER, a buyer account exists, the password is stored only as a hash (BR-4), and the visitor is told that the account was created.

After SIGN IN, a buyer session is open and the buyer portal is shown. After SIGN OUT, the session is closed and the welcome screen is shown.

After EDIT PROFILE, the changed fields are stored and a new password is stored only as a hash.

On failure or on cancel, the stored account is unchanged, no session is opened, and no session is closed.

**Basic Flow**

1. The use case begins when a person chooses to enter the buyer portal.
2. The system shows the welcome screen with the activities SIGN IN and REGISTER. When a buyer session is already open, the system shows the buyer portal instead and adds the activities EDIT PROFILE and SIGN OUT.
{Select Activity}
3. While the person has an activity to perform
3.1. If the REGISTER activity is selected
3.1.1. The system displays the registration form.
{Enter Registration Details}
3.1.2. The visitor enters a username, full name, password, and confirm password, and may enter a residence hall or the value Off-campus.
{Submit Registration}
3.1.3. The visitor submits the form.
3.1.4. The system checks BR-2, BR-3, BR-1, and that the two passwords match.
3.1.5. The system creates the buyer account and stores the password as a hash (BR-4).
3.1.6. The system tells the visitor that the buyer account has been created. The flow of events continues at step 3.
3.2. If the SIGN IN activity is selected
3.2.1. The system displays the login form.
{Enter Credentials}
3.2.2. The buyer enters a username and a password.
{Submit Credentials}
3.2.3. The buyer submits the credentials.
3.2.4. The system finds an active buyer account with that username, checks the password against the stored hash (BR-5), and checks the account state (BR-15).
3.2.5. The system opens a buyer session and shows the buyer portal. The flow of events continues at step 2.
3.3. If the EDIT PROFILE activity is selected
3.3.1. The system shows the current full name. It does not show the password. Residence hall is not editable here.
{Enter Profile Changes}
3.3.2. The buyer changes the full name, the password, or both. A password change includes the current password, the new password, and a confirmation.
{Save Profile}
3.3.3. The buyer saves.
3.3.4. The system checks BR-3 for a new full name and BR-16 for a new password.
3.3.5. The system stores the new full name and, if a password was changed, the new hash (BR-4).
3.3.6. The system confirms which fields were updated. The flow of events continues at step 3.
3.4. If the SIGN OUT activity is selected
3.4.1. The system asks the buyer to confirm.
3.4.2. On confirm, the system closes the session and shows the welcome screen. The flow of events continues at step 2.
4. The use case ends when the person leaves the buyer portal.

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

At {Submit Credentials} if the username belongs to a seller or to an admin,

1. The system says that this account cannot be used on the buyer portal (BR-5).
2. The use case ends. No buyer session is opened.

**A6: Deactivated Account** (exception)

At {Submit Credentials} if the account exists and is not active (BR-15),

1. The system says that the account is deactivated.
2. The use case ends. No buyer session is opened.

**A7: Current Password Wrong** (exception)

At {Save Profile} if a new password was entered and the current password does not match the stored hash,

1. The system says that the current password is incorrect.
2. The password fields are cleared.
3. The flow of events is resumed at {Enter Profile Changes}.

**A8: Nothing Changed** (variant)

At {Save Profile} if no field was changed,

1. The system says that there is nothing to update.
2. The flow of events is resumed at {Enter Profile Changes}.

**A9: Cancel the Activity** (variant)

At any point before {Submit Registration}, or between {Enter Credentials} and {Submit Credentials}, or between {Enter Profile Changes} and {Save Profile}, or at the confirmation of step 3.4.1,

1. The person cancels the activity.
2. The use case ends. Stored data is unchanged, no session is opened, and a session that was already open stays open.

### UC-C2 View Notifications (Buyer)

**Use Case:** View Notifications (Buyer)

**Brief Description**

This use case describes how a buyer reads the notification board. The other use cases create the notifications. This use case does not create them.

**Use-case Diagram**

`Buyer -----> ( View Notifications )`

**Actor:** Buyer. The use case is shared with the Seller and the Admin; on the team diagram the same oval has a line from each of the three actors.

**Preconditions**

A buyer session is open (UC-C1).

**Postconditions**

The notifications the buyer marks as read are stored as read. Notification text and time are unchanged. No other stored data is changed.

**Basic Flow**

1. The use case begins when the buyer opens the notification board.
2. The system shows this buyer's notifications, newest first. Each row shows a category, a title, a message, a timestamp, and whether it has been read.
3. The categories are Offer, Chat, Reminder, Listing, Rating, Account, and System.
{Filter}
4. The buyer may filter by category.
{Mark Read}
5. The buyer may mark one notification as read, or mark all of the visible ones as read.
6. The system stores the read flag.
7. The use case ends when the buyer leaves the board.

The buyer use cases create these notifications:

| Category | Created by | When it is created |
|---|---|---|
| Offer | UC-C5, seller part | A seller accepts, declines, or counters the buyer's offer |
| Chat | UC-C3 | The seller sends a message in the buyer's thread |
| Reminder | UC-C5 | A borrow starts, and again when its due time is reached |
| Listing | UC-A1, admin part | An admin removes a listing on which this buyer has a Pending, Countered, or InProgress deal |
| Rating | UC-C4, seller part | The seller replies to this buyer's review |
| Account | UC-C1, admin part | An admin deactivates the buyer account |
| System | any part | Any other announcement addressed to this buyer |

A due reminder is sent at the start and again at the due time because a test borrow may last only 5 seconds.

**Alternative Flows**

**A1: No Notifications** (variant)

At step 2 if the buyer has no notification,

1. The system shows an empty state.
2. The use case ends when the buyer leaves the board.

**A2: Filter Has No Rows** (variant)

At {Filter} if the chosen category has no notification,

1. The system shows an empty filtered list.
2. The flow of events is resumed at {Filter}.

**A3: Nothing Marked** (variant)

At {Mark Read} if the buyer changes the selection and then leaves without marking anything,

1. The system leaves every read flag unchanged.
2. The flow of events is resumed at {Mark Read}.

### UC-C3 Chat (Buyer)

**Use Case:** Chat (Buyer)

**Brief Description**

This use case describes the private thread between one buyer and the seller of one listing. The buyer reads the history, sends text, searches that history, and can send a formal offer inside the thread. The thread survives the listing.

**Use-case Diagram**

`Buyer -----> ( Chat )`

**Actor:** Buyer. The use case is shared with the Seller, who reads and writes the same thread; the seller side is in Wai Kin's part. On the team diagram the same oval has a line from both actors.

**Preconditions**

A buyer session is open (UC-C1). The buyer opened the thread from a listing detail screen in UC-B1 or from a row in My Deals in UC-C5.

**Postconditions**

The thread for this (buyer, listing) pair exists. Every message sent in this use case is stored with its sender and its time. A message is never deleted when the buyer leaves the thread, and it is not deleted when the listing is removed.

**Basic Flow**

1. The use case begins when the buyer chooses Chat on a listing or on a deal.
2. The system opens the thread for this buyer and this listing, or creates it when this is the first message (BR-11).
3. The system shows the full history, oldest first.
{Compose}
4. The buyer writes a message.
{Send Message}
5. The buyer sends the message.
6. The system checks BR-11, stores the message with its sender and time, and creates a Chat notification for the seller.
7. While the buyer wants to continue, the flow of events returns to {Compose}.
8. The use case ends when the buyer leaves the thread. The history remains stored.

**Alternative Flows**

**A1: Search the History** (variant)

At {Compose} if the buyer enters a keyword,

1. The system shows the messages in this thread whose text contains the keyword, ignoring case.
2. The buyer may clear the keyword, and the system then shows the full history again.
3. The flow of events is resumed at {Compose}.

**A2: Formal Offer from the Thread** (variant)

At {Compose} if the buyer chooses Make Offer,

1. If the listing type is Sell, the system runs the same checks and the same storage as step 12.1 of UC-B1.
2. If the listing type is Lend, the system runs the same checks and the same storage as step 12.2 of UC-B1.
3. If the listing type is Giveaway, the system says that a price and a period do not apply and that the buyer should claim the item instead.
4. On success, the offer is also shown as a message in this thread.
5. The flow of events is resumed at {Compose}.

**A3: Empty or Too Long** (exception)

At {Send Message} if the text does not meet BR-11,

1. The system asks for a message that is non-empty after trimming and at most 2000 characters.
2. The flow of events is resumed at {Compose}.

**A4: Listing Removed** (exception)

At {Compose} if the listing status is Removed,

1. The system still shows the history.
2. The system refuses new messages and new formal offers.
3. The use case ends when the buyer leaves. The history remains stored.

### UC-C4 Rate Seller (Buyer)

**Use Case:** Rate Seller (Buyer)

**Brief Description**

This use case describes how a buyer submits one 1-to-5 star rating and one written review for a finished deal, after which the seller's average rating is recalculated.

**Use-case Diagram**

`Buyer -----> ( Rate Seller )`

**Actor:** Buyer. The use case is shared with the Seller, who reads the review, replies to it, and may report it; the seller side is in Wai Kin's part. On the team diagram the same oval has a line from both actors.

**Preconditions**

A buyer session is open (UC-C1). The deal is Completed or Returned (UC-C5), it belongs to this buyer, and it has no review yet (BR-12).

**Postconditions**

One review is stored for this deal. The seller's average rating is recalculated from the reviews that are not hidden. The review is visible on the seller profile and on that seller's listing pages to every user. On failure or on cancel, no review is stored and the deal stays unrated.

**Basic Flow**

1. The use case begins when the buyer chooses to rate a seller, either at the prompt shown after a deal finishes in UC-C5 or on a finished row of the deal history in UC-C5.
{Enter Review}
2. The system shows the item, the seller, a 1-to-5 star control, and a comment field.
3. The buyer sets the stars and writes a comment.
{Submit Review}
4. The buyer submits the review.
5. The system checks BR-12 and checks that this deal still has no review.
6. The system stores the review and recalculates the seller's average rating from the reviews that are not hidden.
7. The system confirms that the review was saved.
8. The use case ends.

**Alternative Flows**

**A1: Rating Out of Range** (exception)

At {Submit Review} if the stars are missing or are not an integer from 1 to 5,

1. The system says that the rating must be from 1 to 5 stars.
2. The flow of events is resumed at {Enter Review}.

**A2: Empty Comment** (exception)

At {Submit Review} if the comment does not meet BR-12,

1. The system says that a written comment is required and that it is at most 1000 characters.
2. The flow of events is resumed at {Enter Review}.

**A3: Already Reviewed** (exception)

At {Submit Review} if this deal already has a review,

1. The system says that this deal has already been reviewed.
2. The use case ends. No second review is stored.

**A4: Skip** (variant)

At any point before {Submit Review},

1. The buyer skips or cancels.
2. The use case ends. The deal stays unrated and can be rated later from the deal history in UC-C5.

A reply from the seller is not part of this use case. It arrives as a Rating notification (UC-C2).

### UC-C5 Fulfil Deal (Buyer)

**Use Case:** Fulfil Deal (Buyer)

**Brief Description**

This use case is shared by the Buyer and the Seller, and this section writes the Buyer view. It describes what happens after UC-B1 has stored an offer, a borrow request, or a claim: the two sides agree on the terms, the buyer answers a counter price or a counter period, the buyer withdraws the request, the handover is confirmed when the item is received, a borrowed item is returned before its due time or automatically when the due time passes, and the buyer later reads the finished deal in the deal history.

The seller's side of the same use case — accept, decline, counter, and confirm the handover — is written by Wai Kin as `Fulfil Deal (Seller)`. Both views use the status model in Section 3, so the two halves cannot contradict each other.

**Use-case Diagram**

`Buyer -----> ( Fulfil Deal ) <----- Seller`

**Actor:** Buyer. The Seller takes part in the same use case and writes the other view. The system performs the auto-return of an expired borrow (A1).

**Preconditions**

A buyer session is open (UC-C1). At least one of the following holds:

- this buyer has a `Pending` or `Countered` offer, request, or claim stored by UC-B1;
- this buyer has a deal in progress;
- this buyer has at least one finished deal, so the deal history is not empty (otherwise A10 applies).

**Postconditions**

After answering a counter, withdrawing, returning, or completing, the `Offer`, the `Deal`, and the `Listing` match the status model in Section 3, and the seller has been notified.

After a return, the deal has status Returned, the listing is Live again, and both parties are notified.

After a completion, the deal has status Completed, the completed time is recorded, and the listing is Sold or Given.

After the auto-return, the same result holds for the deal whose due time has passed, without either actor doing anything.

Reading the deal history changes no stored data.

**Basic Flow**

1. The use case begins when the buyer opens My Deals.
{View Deals}
2. The system applies the auto-return of A1 to every borrow of this buyer that is InProgress and whose due time has passed, then loads this buyer's rows.
3. The system shows each offer, request, claim, and deal of this buyer with its status, the listing title, the listing type, the price or the borrow period, and the due time where there is one.
{Deal Action}
4. The system offers only the actions that the selected row allows:
    - accept or decline a counter
    - withdraw a Pending or a Countered offer
    - return a borrowed item before the due time
    - mark a bought or a received item complete
    - reopen the listing detail (UC-B1) or open the chat (UC-C3)
5. The buyer chooses one action.
6. The system checks that the row is still in a status that allows that action (Section 3), then updates the `Offer`, the `Deal`, and the `Listing`, and notifies the seller.
7. The system confirms the change and refreshes the row.
8. `While the buyer has a deal action to perform`, the flow of events continues at step 4. When the buyer opens the deal history instead, it continues at step 9.
{View History}
9. The system shows every finished deal of this buyer, newest first. Each row shows the item title, the seller, the deal date, the deal type (Bought, Borrowed, or Received), and the outcome (Completed, Returned, or Cancelled).
{Apply History Criteria}
10. The buyer may set a date range, a category, a seller, and a keyword.
11. The buyer applies the criteria.
12. The system keeps the deals in the date range, in the category, and with that seller, and matches the keyword against the item title and the seller name, ignoring case.
{Open History Row}
13. The buyer may open a row. When that deal has no review, the system offers to rate the seller (UC-C4). The buyer may skip, and a skipped deal can still be rated later.
14. The use case ends when the buyer leaves My Deals or the deal history.

**Alternative Flows**

**A1: Auto-return** (variant)

At {View Deals} if a borrow of this buyer is InProgress and its due time has passed,

1. The system sets that deal to Returned, sets the listing to Live, and notifies the buyer and the seller.
2. The system records that the deal may now be rated.
3. The flow of events continues at step 3.

**A2: Self-return** (variant)

At {Deal Action} if the buyer confirms the return of an InProgress borrow before its due time,

1. The system asks the buyer to confirm.
2. On confirm, the system sets the deal to Returned, sets the listing to Live, and notifies the seller.
3. UC-C4 may be started now. The buyer may skip.
4. The flow of events is resumed at {Deal Action}. The list is refreshed.

**A3: Mark Complete** (variant)

At {Deal Action} if the buyer confirms the completion of an InProgress sale or giveaway,

1. The system asks the buyer to confirm.
2. On confirm, the system sets the deal to Completed, records the completed time, sets the listing to Sold or to Given, and notifies the seller.
3. UC-C4 may be started now. The buyer may skip. A skipped deal can still be rated later in the deal history.
4. The flow of events is resumed at {Deal Action}. The list is refreshed.

**A4: Accept Counter** (variant)

At {Deal Action} if the buyer accepts a countered sale price or a countered borrow period,

1. The system checks that the countered value still meets BR-14 or BR-8, and that the listing is still Live.
2. The system sets the offer to Accepted and creates a deal with status InProgress.
3. The sale listing becomes Reserved. The lend listing becomes Reserved, or Lent when the start time has already passed (Section 3.1).
4. The system notifies the seller.
5. The flow of events is resumed at {Deal Action}.

**A5: Decline Counter** (variant)

At {Deal Action} if the buyer declines a counter,

1. The system sets the offer to Declined and leaves the listing Live.
2. The system notifies the seller.
3. The flow of events is resumed at {Deal Action}.

**A6: Withdraw** (variant)

At {Deal Action} if the buyer withdraws a Pending or a Countered offer,

1. The system sets the offer to Withdrawn.
2. When this was the Reserved giveaway claim and the seller has not answered it, the system sets the listing back to Live.
3. The system notifies the seller.
4. The flow of events is resumed at {Deal Action}.

**A7: Cancel a Confirmation** (variant)

At the confirmation inside A2, A3, A4, A5, or A6,

1. The buyer cancels the confirmation.
2. The flow of events is resumed at {Deal Action}. Stored data is unchanged.

**A8: Row No Longer Actionable** (exception)

At {Deal Action} if the row changed after it was loaded — the seller accepted another buyer, another accepted request took the listing out of Live, the seller declined, the administrator removed the listing, or the due time passed and A1 already returned it,

1. The system says which of these applies and refreshes the row.
2. Nothing is changed by the action that the buyer chose.
3. The flow of events is resumed at {Deal Action}.

**A9: Nothing to Show** (variant)

At {View Deals} if the buyer has no offer and no deal,

1. The system shows an empty state.
2. The use case ends when the buyer leaves My Deals.

**A10: No History** (variant)

At {View History} if the buyer has no finished deal,

1. The system shows an empty state.
2. The use case ends when the buyer leaves the deal history.

**A11: No Match in the History** (variant)

At {Apply History Criteria} if no finished deal matches,

1. The system shows an empty result.
2. The flow of events is resumed at {Apply History Criteria}.

The seller's actions in this use case — accept, decline, counter, and the handover confirmation — are not specified here. They are the Seller view in Wai Kin's part, reachable from {Deal Action} on the seller's side of the same oval.

### UC-B1 Acquire Item

**Use Case:** Acquire Item

**Brief Description**

This use case describes how a buyer finds an item in the marketplace and obtains it, by buying it, by borrowing it, or by claiming it as a giveaway. It also describes how the buyer reports a listing that breaks the marketplace rules. The use case ends as soon as the offer, the borrow request, or the claim has been stored: from that point the two sides have to agree on it and hand over, which is UC-C5 `Fulfil Deal`.

The extension points are {Browse}, {Apply Criteria}, {Select Listing}, {Choose Action}, {Acquire}, {Enter Price}, {Confirm Offer}, {Enter Period}, {Confirm Request}, and {Confirm Claim}. They are one flow because they share one trigger (the buyer wants this item) and one end state (a Pending request for this item exists, or nothing is stored). Reporting is an alternative flow of the same visit, not a second use case.

**Use-case Diagram**

`Buyer -----> ( Acquire Item )`

**Actor:** Buyer. Only the buyer takes part in this use case. What the seller answers, the handover, and the auto-return of an expired borrow are steps of UC-C5.

**Preconditions**

A buyer session is open (UC-C1).

**Postconditions**

After a search, the buyer sees the Live listings that match the current criteria and no listing data is changed.

After a listing is opened, the view count is one greater than before, unless an alternative flow ended the use case before the listing was loaded.

After an acquire action, exactly one of a `SaleOffer`, a `BorrowRequest`, or a `Claim` is stored with status Pending for this buyer and this listing, and for a giveaway the listing becomes Reserved. No other data is changed.

After a report, one open `ListingReport` is stored and the administrators are notified. The report does not change the listing status.

**Basic Flow**

1. The use case begins when the buyer chooses to browse the marketplace.
2. The system loads every listing with status Live and shows them newest first.
{Browse}
3. For each listing the system shows the title, the seller name, the category, the listing type (Sell, Lend, or Giveaway), the price if the type is Sell, the condition, the meet-up location, the posted date, the availability, and the first photo as a thumbnail. A Live listing is shown as Available.
4. The buyer may type a keyword, set filters, and choose a sort.
{Apply Criteria}
5. The buyer applies the criteria.
6. The system keeps the listings whose title or description contains the keyword, ignoring case. The filters for category, listing type, and condition are combined with AND. A price range keeps only Sell listings inside that range. The sort is newest, price low to high, or price high to low. Lend and Giveaway listings have no price, so a price sort places them after the priced listings.
{Select Listing}
7. The buyer selects a listing.
8. The system loads the listing and increases the view count by one (BR-7).
9. The system shows every photo (at most six), the full description, all listing fields, the seller name, the seller's average rating from the reviews that are not hidden, and the availability.
10. The system shows the action that matches the listing type, a Chat button, and a Report Listing button.
{Choose Action}
11. The buyer chooses the action for this listing type.
{Acquire}
12.1. If the type is Sell and the listing is Live
12.1.1. The system displays the offer form.
{Enter Price}
12.1.2. The buyer enters a proposed price in HKD.
{Confirm Offer}
12.1.3. The buyer confirms the offer.
12.1.4. The system checks that the listing is still Live and of type Sell, that the price meets BR-14, and that BR-9 still holds.
12.1.5. The system stores a SaleOffer with status Pending for this buyer and this listing.
12.2. If the type is Lend and the listing is Live
12.2.1. The system displays the start and end fields and shows the listing's lending duration.
{Enter Period}
12.2.2. The buyer enters a proposed start and an end.
{Confirm Request}
12.2.3. The buyer confirms the request.
12.2.4. The system checks that the listing is still Live and of type Lend, that the period meets BR-8, and that BR-9 still holds.
12.2.5. The system stores a BorrowRequest with status Pending.
12.3. If the type is Giveaway and the listing is Live
{Confirm Claim}
12.3.1. The system asks the buyer to confirm the claim. There is no price and there is no date.
12.3.2. The buyer confirms.
12.3.3. The system checks, as one atomic step, that the listing is still Live and of type Giveaway (BR-10).
12.3.4. The system stores the Claim with status Pending and sets the listing to Reserved.
13. The system confirms the submission and says that the request can be followed in My Deals (UC-C5). A sale listing and a lend listing stay Live until the seller answers. A claimed giveaway listing is already Reserved.
14. The use case ends when the buyer leaves the marketplace. When the buyer opens My Deals instead, UC-C5 starts at its step 1.

**Alternative Flows**

**A1: No Match** (variant)

At {Apply Criteria} if no Live listing matches,

1. The system shows an empty list and a short explanation.
2. The flow of events is resumed at {Browse}.

**A2: Criteria Cleared** (variant)

At {Browse} if the buyer clears the keyword and the filters,

1. The system shows all Live listings, newest first.
2. The flow of events is resumed at {Browse}.

**A3: Listing Cannot Be Opened** (exception)

At {Select Listing} if the listing is Removed, or it is not Live and this buyer has no offer and no deal on it,

1. The system says that the listing is not available.
2. The use case ends. The view count is not changed.

**A4: Report a Listing** (variant)

At {Choose Action} if the buyer chooses Report Listing,

1. The system displays a reason field.
2. The buyer writes the reason and submits the report.
3. The system checks BR-13, checks that the listing is not Removed, and checks that this buyer has no other open report on this listing.
4. The system stores one `ListingReport` with status Open and creates a moderation notification for the administrators.
5. The system confirms that the report was sent. The listing status is not changed by the report.
6. The flow of events is resumed at {Choose Action}.

**A5: Report Rejected** (exception)

At {Choose Action} if the report in A4 has an empty reason or a reason longer than 500 characters, if this buyer already has an open report on this listing, or if the listing status is now Removed,

1. The system says which of these applies and stores no report.
2. The flow of events is resumed at {Choose Action}.

**A6: Listing No Longer Live** (exception)

At {Acquire} if the listing is not Live, including when another buyer has just stored the claim on a giveaway,

1. The system rejects the action and says that the item is no longer available.
2. The use case ends. No offer, no request, and no claim is stored.

**A7: Invalid Price** (exception)

At {Confirm Offer} if the price does not meet BR-14,

1. The system says that the price must be a positive HKD amount with at most two decimal places.
2. The flow of events is resumed at {Enter Price}.

**A8: Invalid Period** (exception)

At {Confirm Request} if the end is not after the start, if the length is under 5 seconds, or if the length is greater than the lending duration on the listing (BR-8),

1. The system says that the borrow period is invalid, that the testing minimum is 5 seconds, and that the period cannot exceed the lending duration.
2. The flow of events is resumed at {Enter Period}.

**A9: Open Offer Already Exists** (exception)

At {Confirm Offer} or {Confirm Request} if this buyer already has a Pending or Countered offer on this listing,

1. The system says that the open offer must be withdrawn, accepted, or declined first (BR-9).
2. The use case ends. No second offer is stored.

## 6. Domain class diagram

Figure 1 is the analysis model for the whole marketplace. It is not a diagram of the JavaFX screens. Attributes that would only repeat an association, such as `sellerUsername` on a listing, are omitted. The association carries that fact.

The supplied skeleton stores one `User` with a role field, and it stores several links as strings. That shape is a possible implementation. This diagram uses generalization because the task asks for it. A later implementation can map `Buyer`, `Seller`, and `Admin` onto one table with a role column without changing these rules.

**Figure 1.** Domain class diagram. A hollow triangle is generalization. A filled diamond is composition, drawn at the whole. A plain line is an association. The number next to a class is how many objects of that class take part.

[[FIGURE:class-diagram.svg]]

### 6.1 Classes

| Class | Responsibility |
|---|---|
| User | Abstract account: username, full name, password hash, active flag. Login and profile operations live here. |
| Buyer | A user who browses, offers, claims, returns items, completes deals, rates sellers, and reports listings. Optional residence hall. |
| Seller | A user who posts listings and answers offers and reviews. Optional bio and preferred meet-up places. `/averageRating` is derived from reviews that are not hidden. |
| Admin | A seeded account. There is no self-registration. Approves, rejects, and removes listings, manages users, and hides reviews. |
| Listing | An item offered for sale, lending, or giveaway. Holds the fields from Task 2.3 and the status from Section 3. |
| Photo | One image of a listing. A listing contains at most six, ordered by `displayOrder`. |
| Offer | Abstract request from one buyer on one listing. |
| SaleOffer | A proposed price, and an optional counter price. Only sale offers and borrow requests can be countered. |
| BorrowRequest | A proposed period, and an optional counter period. |
| Claim | A one-step giveaway claim. It cannot be countered. The first stored claim wins (BR-10). |
| Deal | The result of an accepted offer: bought, borrowed, or received. |
| ChatThread | The one thread for a buyer and a listing (BR-11). |
| Message | One stored chat line. `sender` is exactly one User. |
| Notification | One timestamped, categorized notice for one user. |
| Review | One 1-to-5 rating and a written comment for one finished deal. `/hidden` marks a review that an administrator hid, with the reason and the administrator. |
| ListingReport | One report from one buyer about one listing, with its status (BR-13, UC-B1 A4, UC-A3). |

### 6.2 Relationships

| From | Multiplicity | To | Multiplicity | Name | Kind |
|---|---|---|---|---|---|
| Buyer, Seller, Admin | — | User | — | — | generalization |
| SaleOffer, BorrowRequest, Claim | — | Offer | — | — | generalization |
| Photo | 0..6 | Listing | 1 | contains | composition at Listing |
| Message | 0..\* | ChatThread | 1 | contains | composition at ChatThread |
| Seller | 1 | Listing | 0..\* | posts | association |
| Listing | 1 | Offer | 0..\* | receives | association |
| Buyer | 1 | Offer | 0..\* | places | association |
| Offer | 1 | Deal | 0..1 | results in | association |
| Listing | 1 | Deal | 0..1 | fulfilled by | association |
| Buyer | 1 | Deal | 0..\* | agrees | association |
| Seller | 1 | Deal | 0..\* | agrees | association |
| Buyer | 1 | ChatThread | 0..\* | opens | association |
| Seller | 1 | ChatThread | 0..\* | joins | association |
| Listing | 1 | ChatThread | 0..\* | discusses | association |
| User | 1 | Notification | 0..\* | receives | association |
| Buyer | 1 | Review | 0..\* | writes | association |
| Seller | 1 | Review | 0..\* | receives | association |
| Deal | 1 | Review | 0..1 | evaluated by | association |
| Buyer | 1 | ListingReport | 0..\* | files | association |
| Listing | 1 | ListingReport | 0..\* | targets | association |
| User | 1 | Message | 0..\* | sends | association, shown as `Message.sender` |

Reading a row: one Listing contains 0 to 6 Photos, and each Photo belongs to exactly one Listing.

### 6.3 Enumerations

These are the predefined lists. The group can rename a value, but the attributes that use them should stay.

| Enumeration | Values |
|---|---|
| ItemCategory | Electronics, Books, Furniture, Clothing, Sports, Kitchen, Stationery, Other |
| ItemCondition | New, LikeNew, Used, ForParts |
| ListingType | Sell, Lend, Giveaway |
| ListingStatus | PendingReview, Live, Rejected, Reserved, Sold, Lent, Given, Removed |
| MeetupLocation | NorthGate, SouthGate, Library, UniversityCenter, AcademicBuilding, ResidenceHalls, OffCampus |
| OfferStatus | Pending, Countered, Accepted, Declined, Withdrawn |
| DealType | Bought, Borrowed, Received |
| DealStatus | InProgress, Completed, Returned, Cancelled |
| NotificationCategory | Offer, Chat, Reminder, Listing, Rating, Account, System, Submission, Moderation |
| ListingReportStatus | Open, Dismissed, Actioned |

`Submission` and `Moderation` reach an administrator only, and `Dismissed` and `Actioned` are set only by the administrator (UC-A3).

### 6.4 Constraints drawn from the rules

- `User.username` is unique across Buyer, Seller, and Admin.
- A giveaway listing has at most one stored claim while it is Reserved.
- One chat thread per buyer per listing.
- One review per deal.
- One open report per buyer per listing.
- One Pending or Countered offer per buyer per listing.

## 7. Notes for merging

1. Use Style 1 with the same extra headings (Actor, Preconditions, Postconditions) and with no subflows.
2. Use BR-1 for every password in the seller and admin specifications, and use Section 3.1, 3.2, and 3.3 whenever a seller accepts, declines, or counters.
3. Keep the identifiers exactly as they are on the diagram: `UC-C1`, `UC-C2`, `UC-C3`, `UC-C4`, `UC-C5`, `UC-B1`, `UC-S1`, `UC-A1`, `UC-A2`, `UC-A3`. Each member writes their own role view of a shared use case, titled `Manage Account (Buyer)` and `Manage Account (Seller)` and so on, and each view states that the use case is shared.
4. There is no extension table and no `<<extend>>` to match. The contract between the three parts is the 10 ovals of the diagram plus the business rules in Section 2. Do not invent a seventh buyer oval; a new variant belongs in an alternative flow of one of the six.
5. `UC-C5 Fulfil Deal` is written twice: `Fulfil Deal (Buyer)` here and `Fulfil Deal (Seller)` in Wai Kin's part. The seller accepts, declines, counters, and confirms the handover; the buyer answers a counter, withdraws, returns, and completes. Section 3 is the shared status model, so neither view may add a status. `UC-S1 Provide Item` stops at the moment the item is listed and maintained; it no longer contains the answer to a request.
6. If a seller use case needs a concept that is missing from Figure 1, add it to this class diagram rather than drawing a second one.
