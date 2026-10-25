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

- Buyer use case specifications, and the buyer fragment of the use case diagram: Jingren
- Domain class diagram for the whole system: Jingren
- Admin use cases, and the single combined use case diagram: Linfeng
- Seller use cases, and a consistency check of both diagrams: Wai Kin

Seller and admin behaviour is included in the class diagram so the three parts name the same concepts. The steps of those use cases are written by the other members.

The one-paragraph project brief mentions favourites and following sellers. The detailed task list (Task 1.1 to Task 1.10) does not. Those two ideas are out of scope.

**Figure 1.** Buyer use cases. Dashed arrows are `<<extend>>` and point at the base use case. Log In is a precondition, not an `<<include>>`, because the buyer logs in once per session.

[[FIGURE:buyer-use-case-diagram.svg]]

## 1. Style used by the whole group

Style 1 from the course handout. A specification has a basic flow and alternative flows. Extension points are written in `{braces}`. There is no Subflows section.

Every specification in this project also has Actor, Preconditions, and Postconditions, so the three members describe use cases the same way. Alternative flows are marked **variant** (a normal choice or a different success path) or **exception** (a rejection or a failure).

Search, filter, and sort are steps of Browse Marketplace. They are not separate use cases.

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

| ID | Use case | Task |
|---|---|---|
| UC-B1 | Register as Buyer | 1.1 |
| UC-B2 | Log In | 1.2 |
| UC-B3 | Browse Marketplace | 1.3 |
| UC-B4 | View Listing Details | 1.4, BR-7 |
| UC-B5 | Make an Offer | 1.5 Sell |
| UC-B6 | Request to Borrow | 1.5 Lend, BR-8 |
| UC-B7 | Claim a Giveaway | 1.5 Giveaway, BR-10 |
| UC-B8 | Chat with Seller | 1.5 chat, BR-11 |
| UC-B9 | Manage My Deals | 1.6 |
| UC-B10 | Update Profile | 1.7, BR-16 |
| UC-B11 | View Notifications | 1.8 |
| UC-B12 | View Deal History | 1.9 |
| UC-B13 | Rate a Seller | 1.10, BR-12 |
| UC-B14 | Report a Listing | 1.4 report, BR-13 |

`<<extend>>` relationships for the combined diagram:

| Extending use case | Base use case | Condition |
|---|---|---|
| UC-B4 View Listing Details | UC-B3 Browse Marketplace | The buyer selects a listing |
| UC-B4 View Listing Details | UC-B9 Manage My Deals | The buyer reopens a deal |
| UC-B5 Make an Offer | UC-B4 View Listing Details | Type is Sell and status is Live |
| UC-B6 Request to Borrow | UC-B4 View Listing Details | Type is Lend and status is Live |
| UC-B7 Claim a Giveaway | UC-B4 View Listing Details | Type is Giveaway and status is Live |
| UC-B8 Chat with Seller | UC-B4 View Listing Details | The buyer opens chat |
| UC-B8 Chat with Seller | UC-B9 Manage My Deals | The buyer opens chat from a deal |
| UC-B14 Report a Listing | UC-B4 View Listing Details | The buyer reports the listing |
| UC-B13 Rate a Seller | UC-B9 Manage My Deals | The system prompts after the deal ends |
| UC-B13 Rate a Seller | UC-B12 View Deal History | The buyer rates from history |

## 5. Detailed specifications

### UC-B1 Register as Buyer

**Use Case:** Register as Buyer

**Brief Description**

This use case describes how a student or staff member creates a buyer account.

**Use-case Diagram**

Buyer — Register as Buyer. See Figure 1.

**Actor:** Buyer (visitor, not yet logged in)

**Preconditions**

The registration screen can be opened from the welcome screen.

**Postconditions**

On success, a buyer account exists, the password is stored only as a hash, and the visitor is told that registration succeeded. On failure, no account is created.

**Basic Flow**

1. The use case begins when the visitor chooses to register as a buyer.
2. The system displays the registration form.
{Enter Registration Details}
3. The visitor enters a username, full name, password, and confirm password, and may enter a residence hall or the value Off-campus.
{Submit Registration}
4. The visitor submits the form.
5. The system checks BR-2, BR-3, BR-1, and that the two passwords match.
6. The system creates the buyer account and stores the password as a hash (BR-4).
7. The system tells the visitor that the buyer account has been created.
8. The use case ends.

**Alternative Flows**

**A1: Empty Full Name** (exception)

At {Submit Registration} if the full name does not meet BR-3,

1. The system tells the visitor that the full name cannot be empty.
2. The flow of events is resumed at {Enter Registration Details}.

**A2: Passwords Do Not Match** (exception)

At {Submit Registration} if the password and the confirmation differ,

1. The system tells the visitor that the passwords do not match.
2. The flow of events is resumed at {Enter Registration Details}. The password fields are cleared.

**A3: Weak Password** (exception)

At {Submit Registration} if the password does not meet BR-1,

1. The system tells the visitor which password rules failed.
2. The flow of events is resumed at {Enter Registration Details}.

**A4: Username Rejected** (exception)

At {Submit Registration} if the username fails BR-2 or already belongs to a buyer, seller, or admin,

1. The system tells the visitor that the username cannot be used.
2. The flow of events is resumed at {Enter Registration Details}.

**A5: Cancel** (variant)

At any point before {Submit Registration},

1. The visitor cancels registration.
2. The use case ends. No account is created.

### UC-B2 Log In

**Use Case:** Log In

**Brief Description**

This use case describes how a registered buyer opens a buyer session.

**Use-case Diagram**

Buyer — Log In. See Figure 1.

**Actor:** Buyer

**Preconditions**

The person has a buyer account.

**Postconditions**

On success, a buyer session is open and the buyer portal is shown. On failure, no buyer session is opened.

**Basic Flow**

1. The use case begins when the buyer chooses to log in on the buyer portal.
2. The system displays the login form.
{Enter Credentials}
3. The buyer enters a username and a password.
{Submit Login}
4. The buyer submits the credentials.
5. The system finds an active buyer account with that username and checks the password against the stored hash.
6. The system opens a buyer session and shows the buyer portal.
7. The use case ends.

**Alternative Flows**

**A1: Unknown User or Wrong Password** (exception)

At {Submit Login} if no active account has that username, or the password does not match,

1. The system says that the username or password is incorrect. It does not say which one failed.
2. The flow of events is resumed at {Enter Credentials}.

**A2: Wrong Role** (exception)

At {Submit Login} if the username belongs to a seller or an admin,

1. The system says that this account cannot be used on the buyer portal.
2. The use case ends. No buyer session is opened.

**A3: Deactivated Account** (exception)

At {Submit Login} if the account exists and is not active (BR-15),

1. The system says that the account is deactivated.
2. The use case ends.

**A4: Cancel** (variant)

At any point before {Submit Login},

1. The buyer cancels.
2. The use case ends.

### UC-B3 Browse Marketplace

**Use Case:** Browse Marketplace

**Brief Description**

This use case describes how a buyer looks through live listings, including search, filter, and sort.

**Use-case Diagram**

Buyer — Browse Marketplace. UC-B4 extends this use case at {Select Listing}. See Figure 1.

**Actor:** Buyer

**Preconditions**

The buyer is logged in (UC-B2).

**Postconditions**

The buyer sees the live listings that match the current criteria. Listing data is unchanged.

**Basic Flow**

1. The use case begins when the buyer chooses to browse the marketplace.
2. The system loads every listing with status Live and shows them newest first.
3. For each listing the system shows the title, seller name, category, listing type (Sell, Lend, or Giveaway), price if the type is Sell, condition, meet-up location, posted date, availability, and the first photo as a thumbnail. A Live listing is shown as Available.
{Set Criteria}
4. The buyer may type a keyword, set filters, and choose a sort.
{Apply Criteria}
5. The buyer applies the criteria.
6. The system keeps listings whose title or description contains the keyword, ignoring case. Filters for category, listing type, and condition are combined with AND. A price range keeps only Sell listings inside that range. Sort is newest, price low to high, or price high to low. Lend and Giveaway listings have no price, so a price sort places them after the priced listings.
{Select Listing}
7. The buyer may select a listing. That selection is the extension point for UC-B4. Otherwise the buyer leaves browsing.
8. The use case ends when the buyer leaves the browse screen.

**Alternative Flows**

**A1: No Match** (variant)

At {Apply Criteria} if no Live listing matches,

1. The system shows an empty list and a short explanation.
2. The flow of events is resumed at {Set Criteria}.

**A2: Clear Criteria** (variant)

At {Set Criteria} if the buyer clears the keyword and the filters,

1. The system shows all Live listings, newest first.
2. The flow of events is resumed at {Set Criteria}.

### UC-B4 View Listing Details

**Use Case:** View Listing Details

**Brief Description**

This use case describes how a buyer opens one listing and reads it. Opening the screen increases the view count.

**Use-case Diagram**

This use case extends UC-B3 at {Select Listing} and UC-B9 at {Reopen Listing}. UC-B5, UC-B6, UC-B7, UC-B8, and UC-B14 extend this use case at {Choose Action}. See Figure 1.

**Actor:** Buyer

**Preconditions**

The buyer is logged in. The listing exists.

**Postconditions**

The detail screen has been shown and the view count is one greater than before, unless A1 ended the use case before the screen was shown.

**Basic Flow**

1. The use case begins when the buyer selects a listing from Browse Marketplace or reopens one from My Deals.
{Load Listing}
2. The system loads the listing.
3. The system increases the view count by one (BR-7).
4. The system shows every photo (at most six), the full description, all listing fields, the seller name, the seller's average rating from reviews that are not hidden, and the availability.
5. The system shows the action that matches the listing type, a Chat button, and a Report Listing button.
{Choose Action}
6. The buyer may start UC-B5, UC-B6, UC-B7, UC-B8, or UC-B14, where that action is allowed, or go back.
7. The use case ends when the buyer leaves the detail screen.

**Alternative Flows**

**A1: Listing Cannot Be Opened** (exception)

At {Load Listing} if the listing is Removed, or it is not Live and this buyer has no offer and no deal on it,

1. The system says that the listing is not available.
2. The use case ends. The view count is not changed.

**A2: Reopen from My Deals** (variant)

At {Load Listing} if the buyer opens the listing from My Deals and the listing is Reserved, Sold, Lent, or Given for this buyer,

1. The system shows the detail screen even though the listing is not in the public browse list.
2. The flow of events continues at step 3.

### UC-B5 Make an Offer

**Use Case:** Make an Offer

**Brief Description**

This use case describes how a buyer proposes a price for a Sell listing.

**Use-case Diagram**

This use case extends UC-B4 at {Choose Action} when the type is Sell and the status is Live. The same checks are used when a formal offer is sent from UC-B8.

**Actor:** Buyer

**Preconditions**

The buyer is logged in and is viewing a Live Sell listing. The buyer has no Pending or Countered offer on this listing (BR-9).

**Postconditions**

On success, a SaleOffer with status Pending is stored, the buyer sees a confirmation, and the offer appears in My Deals. The listing stays Live until the offer is accepted.

**Basic Flow**

1. The use case begins when the buyer chooses to make an offer.
{Enter Price}
2. The system displays the offer form.
3. The buyer enters a proposed price in HKD.
{Confirm Offer}
4. The buyer confirms the offer.
5. The system checks that the listing is still Live and of type Sell, that the price meets BR-14, and that BR-9 still holds.
6. The system stores a SaleOffer with status Pending for this buyer and this listing.
7. The system confirms the submission and shows the offer in My Deals.
8. The use case ends.

**Alternative Flows**

**A1: Listing No Longer Live** (exception)

At {Confirm Offer} if the listing is not Live,

1. The system rejects the offer and says that the listing is no longer available.
2. The use case ends. No offer is stored.

**A2: Invalid Price** (exception)

At {Confirm Offer} if the price does not meet BR-14,

1. The system says that the price must be a positive HKD amount with at most two decimal places.
2. The flow of events is resumed at {Enter Price}.

**A3: Open Offer Already Exists** (exception)

At {Confirm Offer} if this buyer already has a Pending or Countered offer on this listing,

1. The system says that the open offer must be withdrawn, accepted, or declined first.
2. The use case ends.

**A4: Cancel** (variant)

At any point before {Confirm Offer},

1. The buyer cancels.
2. The use case ends. No offer is stored.

### UC-B6 Request to Borrow

**Use Case:** Request to Borrow

**Brief Description**

This use case describes how a buyer asks to borrow a Lend listing for a proposed period.

**Use-case Diagram**

This use case extends UC-B4 at {Choose Action} when the type is Lend and the status is Live. The same checks are used when a formal request is sent from UC-B8.

**Actor:** Buyer

**Preconditions**

The buyer is logged in and is viewing a Live Lend listing. BR-9 holds: no Pending or Countered request on this listing.

**Postconditions**

On success, a BorrowRequest with status Pending is stored and the buyer sees a confirmation. The listing stays Live until the request is accepted.

**Basic Flow**

1. The use case begins when the buyer chooses to request a borrow.
{Enter Period}
2. The system displays the start and end fields and shows the listing's lending duration.
3. The buyer enters a proposed start and end.
{Confirm Request}
4. The buyer confirms the request.
5. The system checks that the listing is still Live and of type Lend, that the period meets BR-8, and that BR-9 still holds.
6. The system stores a BorrowRequest with status Pending.
7. The system confirms the submission and shows the request in My Deals.
8. The use case ends.

**Alternative Flows**

**A1: Listing No Longer Live** (exception)

At {Confirm Request} if the listing is not Live,

1. The system rejects the request and says that the listing is no longer available.
2. The use case ends. No request is stored.

**A2: Invalid Period** (exception)

At {Confirm Request} if the end is not after the start, or the length is under 5 seconds,

1. The system says that the borrow period is invalid. The testing minimum is 5 seconds.
2. The flow of events is resumed at {Enter Period}.

**A3: Longer than the Listing Allows** (exception)

At {Confirm Request} if the requested length is greater than the listing's lending duration,

1. The system says that the request exceeds the lending duration.
2. The flow of events is resumed at {Enter Period}.

**A4: Open Request Already Exists** (exception)

At {Confirm Request} if BR-9 is violated,

1. The system says that the open request must be resolved first.
2. The use case ends.

**A5: Cancel** (variant)

At any point before {Confirm Request},

1. The buyer cancels.
2. The use case ends. No request is stored.

### UC-B7 Claim a Giveaway

**Use Case:** Claim a Giveaway

**Brief Description**

This use case describes how a buyer claims a Giveaway listing in one confirmation. Only the first stored claim is kept.

**Use-case Diagram**

This use case extends UC-B4 at {Choose Action} when the type is Giveaway and the status is Live.

**Actor:** Buyer

**Preconditions**

The buyer is logged in and is viewing a Live Giveaway listing.

**Postconditions**

On success, one Claim with status Pending is stored, the listing status is Reserved, and the buyer sees a confirmation. Any concurrent claim fails. The seller still accepts or declines this claim (seller specification). A decline returns the listing to Live.

**Basic Flow**

1. The use case begins when the buyer chooses to claim the item.
{Confirm Claim}
2. The system asks the buyer to confirm the claim. There is no price and no date.
3. The buyer confirms.
4. The system checks, as one atomic step, that the listing is still Live and of type Giveaway (BR-10).
5. The system stores the Claim with status Pending and sets the listing to Reserved.
6. The system confirms the claim and shows it in My Deals.
7. The use case ends.

**Alternative Flows**

**A1: Already Taken** (exception)

At {Confirm Claim} if the listing is not Live, including when another buyer has just stored a claim,

1. The system rejects the claim and says that the item is no longer available.
2. The use case ends. No second claim is stored.

**A2: Cancel** (variant)

At any point before {Confirm Claim},

1. The buyer cancels.
2. The use case ends. The listing stays Live.

### UC-B8 Chat with Seller

**Use Case:** Chat with Seller

**Brief Description**

This use case describes the private thread between one buyer and the seller of one listing. The buyer can send text, search the history, and send a formal offer.

**Use-case Diagram**

This use case extends UC-B4 and UC-B9. See Figure 1.

**Actor:** Buyer. The seller reads and writes the same thread; sending from the seller side is in the seller specification.

**Preconditions**

The buyer is logged in and has opened a listing or a deal on that listing.

**Postconditions**

The thread for this buyer and this listing exists. Every message sent in this use case is stored with its sender and time. The history is not deleted when the buyer leaves.

**Basic Flow**

1. The use case begins when the buyer chooses Chat.
2. The system opens the thread for this buyer and this listing, or creates it if this is the first message (BR-11).
3. The system shows the full history, oldest first.
{Compose}
4. The buyer writes a message.
{Send Message}
5. The buyer sends it.
6. The system checks BR-11, stores the message, and creates a chat notification for the seller.
7. While the buyer wants to continue, the flow returns to {Compose}.
8. The use case ends when the buyer leaves the thread. The history remains stored.

**Alternative Flows**

**A1: Search History** (variant)

At {Compose} if the buyer enters a keyword,

1. The system shows the messages in this thread whose text contains the keyword, ignoring case.
2. The buyer may clear the keyword. The system then shows the full history.
3. The flow of events is resumed at {Compose}.

**A2: Formal Offer** (variant)

At {Compose} if the buyer chooses Make Offer,

1. If the listing type is Sell, the system runs the same checks and storage as UC-B5.
2. If the listing type is Lend, the system runs the same checks and storage as UC-B6.
3. If the listing type is Giveaway, the system says that a price or a period does not apply and that the buyer should claim the item.
4. On success, the offer is also shown as a message in this thread.
5. The flow of events is resumed at {Compose}.

**A3: Empty or Too Long** (exception)

At {Send Message} if the text does not meet BR-11,

1. The system asks for a non-empty message of at most 2000 characters.
2. The flow of events is resumed at {Compose}.

**A4: Listing Removed** (exception)

At {Compose} if the listing status is Removed,

1. The system still shows the history.
2. The system refuses new messages and new formal offers.
3. The use case ends when the buyer leaves. The history remains stored.

### UC-B9 Manage My Deals

**Use Case:** Manage My Deals

**Brief Description**

This use case describes how a buyer reviews offers, borrow requests, claims, and deals, and how the buyer returns an item, finishes a deal, answers a counter, or withdraws.

**Use-case Diagram**

Buyer — Manage My Deals. UC-B4, UC-B8, and UC-B13 extend this use case. See Figure 1.

**Actor:** Buyer. Auto-return is performed by the system.

**Preconditions**

The buyer is logged in.

**Postconditions**

The list matches the buyer's stored offers and deals. Any return, completion, acceptance, decline, or withdrawal confirmed in this use case has been saved, and the seller has been notified.

**Basic Flow**

1. The use case begins when the buyer opens My Deals.
{Check Due Date}
2. The system applies auto-return to every borrowed deal whose due time has passed (see A1), then loads the list.
3. The system shows each of this buyer's offers, requests, claims, and deals with its status, listing title, type, price or period, and due time where there is one.
{Select Row}
4. The buyer selects a row.
{Deal Action}
5. The buyer may reopen the listing (UC-B4 at {Reopen Listing}), open the chat (UC-B8), or choose the action that the row allows:
    - accept or decline a counter
    - withdraw a Pending or Countered offer
    - return a borrowed item before the due time
    - mark a bought or received item complete
6. The system updates the offer, the deal, and the listing using the status model in Section 3, and notifies the seller.
7. The buyer may select another row. The use case ends when the buyer leaves My Deals.

**Alternative Flows**

**A1: Auto-return** (variant)

At {Check Due Date} if a borrowed deal is InProgress and its due time has passed,

1. The system sets that deal to Returned, sets the listing to Live, and notifies the buyer and the seller.
2. {Prompt Rating} The system records that this deal can now be rated. UC-B13 extends this point. The buyer may skip.
3. The flow of events continues at step 3 of the basic flow.

**A2: Self-return** (variant)

At {Deal Action} if the buyer confirms the return of an InProgress borrow before the due time,

1. The system asks the buyer to confirm.
2. On confirm, the system sets the deal to Returned, sets the listing to Live, and notifies the seller.
3. {Prompt Rating} UC-B13 extends this point. The buyer may skip.
4. The flow of events is resumed at {Select Row}. The list is refreshed.

**A3: Mark Complete** (variant)

At {Deal Action} if the buyer confirms completion of an InProgress sale or giveaway,

1. The system asks the buyer to confirm.
2. On confirm, the system sets the deal to Completed, records the completed time, sets the listing to Sold or Given, and notifies the seller.
3. {Prompt Rating} The system prompts the buyer to rate the seller. UC-B13 extends this point. The buyer may skip. A skipped deal can be rated later from UC-B12.
4. The flow of events is resumed at {Select Row}.

**A4: Accept Counter** (variant)

At {Deal Action} if the buyer accepts a countered sale price or a countered borrow period,

1. The system sets the offer to Accepted and creates a deal with status InProgress.
2. A sale listing becomes Reserved. A borrow listing becomes Reserved, or Lent if the start time has already passed.
3. The system notifies the seller.
4. The flow of events is resumed at {Select Row}.

**A5: Decline Counter** (variant)

At {Deal Action} if the buyer declines a counter,

1. The system sets the offer to Declined and leaves the listing Live.
2. The system notifies the seller.
3. The flow of events is resumed at {Select Row}.

**A6: Withdraw** (variant)

At {Deal Action} if the buyer withdraws a Pending or Countered offer,

1. The system sets the offer to Withdrawn.
2. If this was the Reserved giveaway claim and the seller has not accepted it, the system sets the listing back to Live.
3. The system notifies the seller.
4. The flow of events is resumed at {Select Row}.

**A7: Nothing to Show** (variant)

At step 3 if the buyer has no offers and no deals,

1. The system shows an empty state.
2. The use case ends when the buyer leaves.

**A8: Cancel a Confirmation** (variant)

At the confirmation inside A2, A3, A4, A5, or A6,

1. The buyer cancels the confirmation.
2. The flow of events is resumed at {Deal Action}. Stored data is unchanged.

### UC-B10 Update Profile

**Use Case:** Update Profile

**Brief Description**

This use case describes how a buyer changes a full name, a password, or both.

**Use-case Diagram**

Buyer — Update Profile. See Figure 1.

**Actor:** Buyer

**Preconditions**

The buyer is logged in.

**Postconditions**

On success, the changed fields are stored and the buyer sees a confirmation. A new password is stored only as a hash. On failure, the stored profile is unchanged.

**Basic Flow**

1. The use case begins when the buyer chooses to edit the profile.
2. The system shows the current full name. It does not show the password. Residence hall is not editable here.
{Enter Changes}
3. The buyer changes the full name, the password, or both. A password change includes the current password, the new password, and a confirmation.
{Save Profile}
4. The buyer saves.
5. The system checks BR-3 for a new full name and BR-16 for a new password.
6. The system stores the new full name and, if a password was changed, the new hash.
7. The system confirms which fields were updated.
8. The use case ends.

**Alternative Flows**

**A1: Invalid Full Name** (exception)

At {Save Profile} if the full name was edited and does not meet BR-3,

1. The system says that the full name cannot be empty.
2. The flow of events is resumed at {Enter Changes}.

**A2: Current Password Wrong** (exception)

At {Save Profile} if a new password was entered and the current password does not match the stored hash,

1. The system says that the current password is incorrect.
2. The flow of events is resumed at {Enter Changes}. The password fields are cleared.

**A3: New Password Rejected** (exception)

At {Save Profile} if the new password fails BR-1 or does not match its confirmation,

1. The system says which rule failed.
2. The flow of events is resumed at {Enter Changes}.

**A4: Nothing Changed** (variant)

At {Save Profile} if no field was changed,

1. The system says that there is nothing to update.
2. The use case ends.

**A5: Cancel** (variant)

At any point before {Save Profile},

1. The buyer cancels.
2. The use case ends. The stored profile is unchanged.

### UC-B11 View Notifications

**Use Case:** View Notifications

**Brief Description**

This use case describes how a buyer reads the notification board. Other use cases create the notifications. This use case does not create them.

**Use-case Diagram**

Buyer — View Notifications. See Figure 1.

**Actor:** Buyer

**Preconditions**

The buyer is logged in.

**Postconditions**

Notifications the buyer marks as read are stored as read. Notification text and time are unchanged.

**Basic Flow**

1. The use case begins when the buyer opens the notification board.
2. The system shows this buyer's notifications, newest first. Each row shows a category, a title, a message, a timestamp, and whether it has been read.
3. The categories are Offer, Chat, Reminder, Listing, Rating, Account, and System.
{Filter}
4. The buyer may filter by category.
{Mark Read}
5. The buyer may mark one notification as read, or mark all of the visible ones as read.
6. The use case ends when the buyer leaves the board.

The buyer specifications create these notifications:

| Category | When it is created |
|---|---|
| Offer | A seller accepts, declines, or counters the buyer's offer |
| Chat | The seller sends a message in the buyer's thread |
| Reminder | A borrow starts, and again when its due time is reached |
| Listing | An admin removes a listing on which this buyer has a Pending, Countered, or InProgress deal |
| Rating | The seller replies to this buyer's review |
| Account | An admin deactivates the buyer account |
| System | Any other announcement addressed to this buyer |

A due reminder is sent at the start and at the due time because a test borrow may last only 5 seconds.

**Alternative Flows**

**A1: No Notifications** (variant)

At step 2 if the buyer has none,

1. The system shows an empty state.
2. The use case ends when the buyer leaves.

**A2: Filter Has No Rows** (variant)

At {Filter} if the chosen category has no notifications,

1. The system shows an empty filtered list.
2. The flow of events is resumed at {Filter}.

### UC-B12 View Deal History

**Use Case:** View Deal History

**Brief Description**

This use case describes how a buyer searches the record of finished deals.

**Use-case Diagram**

Buyer — View Deal History. UC-B13 extends this use case when the buyer rates an unrated deal. See Figure 1.

**Actor:** Buyer

**Preconditions**

The buyer is logged in.

**Postconditions**

The buyer sees the finished deals that match the criteria. Opening this screen does not change a deal. A deal is added here automatically when it becomes Completed, Returned, or Cancelled.

**Basic Flow**

1. The use case begins when the buyer opens Deal History.
2. The system shows every finished deal for this buyer, newest first. Each row shows the item title, seller, deal date, deal type (Bought, Borrowed, or Received), and outcome (Completed, Returned, or Cancelled).
{Set History Criteria}
3. The buyer may set a date range, a category, a seller, and a keyword.
{Apply History Criteria}
4. The buyer applies the criteria.
5. The system keeps deals in the date range, in the category, and with that seller. The keyword is matched against the item title and the seller name, ignoring case.
{Open History Row}
6. The buyer may open a row. If that deal has no review, UC-B13 extends this point.
7. The use case ends when the buyer leaves the screen.

**Alternative Flows**

**A1: No History** (variant)

At step 2 if the buyer has no finished deal,

1. The system shows an empty state.
2. The use case ends when the buyer leaves.

**A2: No Match** (variant)

At {Apply History Criteria} if nothing matches,

1. The system shows an empty result.
2. The flow of events is resumed at {Set History Criteria}.

### UC-B13 Rate a Seller

**Use Case:** Rate a Seller

**Brief Description**

This use case describes how a buyer submits one rating and one written review for a finished deal.

**Use-case Diagram**

This use case extends UC-B9 at {Prompt Rating} and UC-B12 at {Open History Row}. See Figure 1.

**Actor:** Buyer

**Preconditions**

The buyer is logged in. The deal is Completed or Returned, belongs to this buyer, and has no review yet (BR-12).

**Postconditions**

On success, one review is stored, the seller's average rating is recalculated from reviews that are not hidden, and the review is visible on the seller profile and on that seller's listing pages. On failure or cancel, no review is stored.

**Basic Flow**

1. The use case begins when the buyer chooses to rate a seller, from the prompt in UC-B9 or from a history row in UC-B12.
{Enter Review}
2. The system shows the item, the seller, a 1-to-5 star control, and a comment field.
3. The buyer sets the stars and writes a comment.
{Submit Review}
4. The buyer submits the review.
5. The system checks BR-12 and that this deal still has no review.
6. The system stores the review and recalculates the seller's average rating.
7. The system confirms that the review was saved.
8. The use case ends.

**Alternative Flows**

**A1: Rating Out of Range** (exception)

At {Submit Review} if the stars are missing or not an integer from 1 to 5,

1. The system says that the rating must be from 1 to 5 stars.
2. The flow of events is resumed at {Enter Review}.

**A2: Empty Comment** (exception)

At {Submit Review} if the comment does not meet BR-12,

1. The system says that a written comment is required, up to 1000 characters.
2. The flow of events is resumed at {Enter Review}.

**A3: Already Reviewed** (exception)

At {Submit Review} if this deal already has a review,

1. The system says that this deal has already been reviewed.
2. The use case ends.

**A4: Skip** (variant)

At any point before {Submit Review},

1. The buyer skips or cancels.
2. The use case ends. The deal stays unrated and can be rated later from UC-B12.

A reply from the seller is not part of this use case. It arrives as a Rating notification (UC-B11).

### UC-B14 Report a Listing

**Use Case:** Report a Listing

**Brief Description**

This use case describes how a buyer reports a listing to the administrators.

**Use-case Diagram**

This use case extends UC-B4 at {Choose Action}. See Figure 1.

**Actor:** Buyer

**Preconditions**

The buyer is logged in and is viewing a listing that is not Removed. The buyer has no open report on this listing (BR-13).

**Postconditions**

On success, one open ListingReport is stored and the administrators are notified. The listing status is not changed by the report itself.

**Basic Flow**

1. The use case begins when the buyer chooses Report Listing.
{Enter Reason}
2. The system displays a reason field.
3. The buyer writes the reason.
{Submit Report}
4. The buyer submits the report.
5. The system checks BR-13.
6. The system stores a ListingReport with status Open and creates a moderation notification for the administrators.
7. The system confirms that the report was sent.
8. The use case ends.

**Alternative Flows**

**A1: Empty Reason** (exception)

At {Submit Report} if the reason does not meet BR-13,

1. The system says that a reason is required, up to 500 characters.
2. The flow of events is resumed at {Enter Reason}.

**A2: Report Already Open** (exception)

At {Submit Report} if this buyer already has an open report on this listing,

1. The system says that a report is already open.
2. The use case ends.

**A3: Listing Removed** (exception)

At {Submit Report} if the listing status is now Removed,

1. The system says that the listing is no longer available.
2. The use case ends. No report is stored.

**A4: Cancel** (variant)

At any point before {Submit Report},

1. The buyer cancels.
2. The use case ends. No report is stored.

## 6. Domain class diagram

Figure 2 is the analysis model for the whole marketplace. It is not a diagram of the JavaFX screens. Attributes that would only repeat an association, such as `sellerUsername` on a listing, are omitted. The association carries that fact.

The supplied skeleton stores one `User` with a role field, and it stores several links as strings. That shape is a possible implementation. This diagram uses generalization because the task asks for it. A later implementation can map `Buyer`, `Seller`, and `Admin` onto one table with a role column without changing these rules.

**Figure 2.** Domain class diagram. A hollow triangle is generalization. A filled diamond is composition, drawn at the whole. A plain line is an association. The number next to a class is how many objects of that class take part.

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
| Review | One 1-to-5 rating and a written comment for one finished deal. |
| ListingReport | One open report from one buyer about one listing. |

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
| NotificationCategory | Offer, Chat, Reminder, Listing, Rating, Account, System |

### 6.4 Constraints drawn from the rules

- `User.username` is unique across Buyer, Seller, and Admin.
- A giveaway listing has at most one stored claim while it is Reserved.
- One chat thread per buyer per listing.
- One review per deal.
- One open report per buyer per listing.
- One Pending or Countered offer per buyer per listing.

## 7. Notes for merging

1. Use Style 1 with the same extra headings (Actor, Preconditions, Postconditions) and with no subflows.
2. Use BR-1 for every password in the seller and admin specifications.
3. Use the status tables in Section 3 when a seller accepts, declines, or counters.
4. Add the seller and admin ovals to Figure 1. Do not rename the buyer use cases; the extension table in Section 4 is the contract.
5. If a seller use case needs a concept that is missing from Figure 2, add it to this class diagram rather than drawing a second one.
