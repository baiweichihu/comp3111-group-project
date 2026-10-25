# Activity 1 — Use Case List

Owner: Linfeng (Admin specifications + team use-case diagram)
Rules applied: [`../CONVENTIONS.md`](../CONVENTIONS.md) · R1 no use-case generalization · R2 ASU Style 1 · R3 merge by business goal · R4 no Time actor
Figure: [`use-case-diagram.drawio`](use-case-diagram.drawio)

---

## 1. Actors

| Actor | Notes |
|---|---|
| **Buyer** | Self-registers. Browses, acquires items, fulfils the resulting deal, rates sellers. |
| **Seller** | Self-registers. Posts and maintains items, fulfils the resulting deal, replies to reviews. |
| **Admin** | Pre-seeded, **no registration**. Reviews listings, manages users, monitors the platform. |

No `Time` / `Scheduler` actor: auto-return on borrow expiry and due-date reminders are system-initiated steps inside the flows.

---

## 2. Use cases (10 total)

| ID | Use Case | Actor(s) | Covered tasks | Scope |
|---|---|---|---|---|
| **UC-C1** | Manage Account | Buyer, Seller, Admin | 1.1, 1.2, 1.6 · 2.1, 2.2, 2.5 · 3.1, 3.4 | Register, log in, log out, view and edit own profile, change password |
| **UC-C2** | View Notifications | Buyer, Seller, Admin | 1.7 · 2.6 · 3.6 | Notification board: list, filter by category, mark read, jump to the related screen |
| **UC-C3** | Chat | Buyer, Seller | Project Brief | One thread per (buyer, listing); send, read, search; thread survives the listing |
| **UC-C4** | Rate Seller | Buyer (submit), Seller (reply / report) | 1.9 · 2.8 | Submit 1–5 stars + comment after a finished deal; seller views, replies, flags; average recalculated |
| **UC-C5** | Fulfil Deal | Buyer, Seller | 1.5, 1.8 · the request-handling part of 2.4 | After a request exists: accept / decline / counter, respond to a counter, withdraw, confirm handover, self-return, auto-return on expiry; My Deals tracking; deal history; rating prompt |
| **UC-B1** | Acquire Item | Buyer | 1.3, 1.4 | Browse, search, filter, view details, report a listing, then **buy / borrow / claim** by listing type. The use case ends when the request is stored as Pending |
| **UC-S1** | Provide Item | Seller | 2.3, 2.4, 2.7 | Post an item (Sell / Lend / Giveaway) with photos, edit it, remove it, set availability, own-listing list, seller statistics |
| **UC-A1** | Administer Listings | Admin | 3.2, 3.7 | Review queue: approve or reject with a mandatory reason; edit any listing; add a listing on behalf of a seller; take down or delete with a reason |
| **UC-A2** | Administer Users | Admin | 3.3 | Search buyers and sellers; edit; deactivate / reactivate; permanently delete with a typed confirmation |
| **UC-A3** | Monitor Platform | Admin | 3.5, 3.8, Project Brief | Read-only oversight of all deals and all ratings; hide or restore an inappropriate rating; handle reported content |

### Per-actor view (6 / 6 / 5)

| Actor | Use cases |
|---|---|
| Buyer | UC-C1, UC-C2, UC-C3, UC-C4, **UC-C5**, UC-B1 |
| Seller | UC-C1, UC-C2, UC-C3, UC-C4, **UC-C5**, UC-S1 |
| Admin | UC-C1, UC-C2, UC-A1, UC-A2, UC-A3 |

The split is 6 / 6 / 5 on purpose. Forcing 5 / 5 / 5 would mean inventing an oval with no business goal behind it, which R3 forbids.

---

## 3. Shared use cases

| ID | Shared by | Same core | Difference expressed inside the flow |
|---|---|---|---|
| UC-C1 | Buyer, Seller, Admin | Credential check, role match, session, password hashing | Buyer / Seller have a REGISTER activity and different registration fields; Admin has no register and edits a different field set |
| UC-C2 | Buyer, Seller, Admin | List, category filter, timestamp, read flag, jump | Category sets differ (e.g. Admin adds Submission / Moderation) |
| UC-C3 | Buyer, Seller | One thread per (buyer, listing) | Admin has no chat |
| UC-C4 | Buyer, Seller | One `Review` record and its lifecycle | Buyer submits; Seller reads, replies, reports |
| UC-C5 | Buyer, Seller | One `Offer` / `Deal` record and the status model | Buyer offers, counters back, withdraws, returns, completes; Seller accepts, declines, counters, confirms handover |

On the diagram each shared use case is **one oval**, connected to every actor that takes part. In the specification section, each owner writes their own role view, titled `Manage Account (Buyer)` / `Manage Account (Admin)` / `Fulfil Deal (Buyer)` and so on, with a line stating that the use case is shared.

---

## 4. Granularity: why the ovals are this big

The reference is Lecture 9 Exercise (Citygas), where a whole billing system collapses into `Bill Customer`, `Process Payment`, `Terminate Account`. Inside those three ovals sit meter reading (three different sources), prorated bills for a building sale, no separate bill after a meter repair, cheque recording plus bank deposit, autopay statement ingestion, service cut-off and the termination notice. Some of those sub-tasks are performed for some customers and never for others — the residential customer who phones in a reading never touches the handheld upload — and they are still steps and alternative flows, not separate ovals.

The same test is applied here. Browse, search, and filter are steps of `Acquire Item`. Buy, borrow, and claim are three branches of one step. Accept, decline, counter, return, complete are steps of `Fulfil Deal`. A sub-task becomes its own use case only when **all** of the following hold:

1. it has its own trigger (who or what starts it);
2. it leaves the business in a state that is observable on its own;
3. it can be started and completed alone, without another use case being in progress at the same time;
4. it is not merely a step of another use case.

`Acquire Item` and `Fulfil Deal` are split at that line, and nowhere else. `Acquire Item` ends when a `Pending` request exists. `Fulfil Deal` begins after a request exists and ends when the deal reaches a terminal status. Sequence between two use cases (you cannot rate a seller without a finished deal, UC-C4 depends on UC-C5) is a precondition, not a reason to merge or to split.

---

## 5. Relationships between use cases

**None.** 0 `<<extend>>`, 0 `<<include>>`, 0 generalization.

Why: the variants that would otherwise need relationships are merged into the flows instead (R3), e.g. the three listing types are `If SELL / LEND / GIVEAWAY activity is selected` branches inside UC-B1, and the review prompt after a finished deal is a step inside UC-C5 that leads to UC-C4. Login is a **precondition** of every logged-in use case, not an `<<include>>`.

---

## 6. Task coverage matrix

| Task | UC | Task | UC | Task | UC |
|---|---|---|---|---|---|
| 1.1 Buyer registration | C1 | 2.1 Seller registration | C1 | 3.1 Admin login | C1 |
| 1.2 Buyer login | C1 | 2.2 Seller login | C1 | 3.2 Listing review | A1 |
| 1.3 Browse marketplace | B1 | 2.3 Create listing | S1 | 3.3 Manage users | A2 |
| 1.4 Offer / borrow / claim | B1 | 2.4 My listings | S1 (post, edit, remove) / C5 (accept, decline, counter) | 3.4 Admin profile | C1 |
| 1.5 My deals | C5 | 2.5 Seller profile | C1 | 3.5 All deals record | A3 |
| 1.6 Buyer profile | C1 | 2.6 Seller notifications | C2 | 3.6 Admin notifications | C2 |
| 1.7 Buyer notifications | C2 | 2.7 Seller statistics | S1 | 3.7 Manage all listings | A1 |
| 1.8 Deal history | C5 | 2.8 Review handling | C4 | 3.8 Seller ratings overview | A3 |
| 1.9 Rate sellers | C4 | Chat (Brief) | C3 | Handle reports (Brief) | A3 |
| Favourites / following (Brief, unnumbered) | out of scope | Borrow auto-return & reminders | C5 / C2 flow steps | — | — |

All 28 numbered subtasks plus the Brief-only capabilities are covered.

---

## 7. Who writes which specification

| Owner | Specifications | Count |
|---|---|---|
| Jingren | UC-C1 (Buyer), UC-C2 (Buyer), UC-C3 (Buyer), UC-C4 (Buyer), UC-C5 (Buyer), UC-B1 | 6 |
| Wai Kin | UC-C1 (Seller), UC-C2 (Seller), UC-C3 (Seller), UC-C4 (Seller), UC-C5 (Seller), UC-S1 | 6 |
| Linfeng | UC-C1 (Admin), UC-C2 (Admin), UC-A1, UC-A2, UC-A3 | 5 |

UC-C5 is the only use case that both a buyer view and a seller view must cover, so Wai Kin's `Fulfil Deal (Seller)` and Jingren's `Fulfil Deal (Buyer)` must not contradict each other. Section 3 of Jingren's file (the status model) is the contract.

---

## 8. Open items

1. **Buyer-side reporting** — Task 3.6 mentions reported listings but Task 1 requires no buyer reporting entry point. Reporting is kept as one alternative flow of UC-B1. Ask the TA if a separate use case is expected.
2. **Admin "add user"** — the Project Brief says admins can add users; Task 3.3 does not. Ask the TA before adding an ADD activity to UC-A2.
