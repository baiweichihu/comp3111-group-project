# Activity 1 — Use Case List

Owner: Linfeng (Admin specifications + team use-case diagram)
Rules applied: [`../CONVENTIONS.md`](../CONVENTIONS.md) · R1 no use-case generalization · R2 ASU Style 1 · R3 merge by business goal · R4 no Time actor
Figure: [`use-case-diagram.drawio`](use-case-diagram.drawio)

---

## 1. Actors

| Actor | Notes |
|---|---|
| **Buyer** | Self-registers. Browses, acquires items, rates sellers. |
| **Seller** | Self-registers. Posts and sells items, answers buyers, replies to reviews. |
| **Admin** | Pre-seeded, **no registration**. Reviews listings, manages users, monitors the platform. |

No `Time` / `Scheduler` actor: auto-return on borrow expiry and due-date reminders are system-initiated steps inside the flows.

---

## 2. Use cases (9 total)

| ID | Use Case | Actor(s) | Covered tasks | Scope |
|---|---|---|---|---|
| **UC-C1** | Manage Account | Buyer, Seller, Admin | 1.1, 1.2, 1.6 · 2.1, 2.2, 2.5 · 3.1, 3.4 | Register, log in, log out, view and edit own profile, change password |
| **UC-C2** | View Notifications | Buyer, Seller, Admin | 1.7 · 2.6 · 3.6 | Notification board: list, filter by category, mark read, jump to the related screen |
| **UC-C3** | Chat | Buyer, Seller | Project Brief | One thread per (buyer, listing); send, read, search; thread survives the listing |
| **UC-C4** | Rate Seller | Buyer (submit), Seller (reply / report) | 1.9 · 2.8 | Submit 1–5 stars + comment after a finished deal; seller views, replies, flags; average recalculated |
| **UC-B1** | Acquire Item | Buyer | 1.3, 1.4, 1.5, 1.8 | Browse, search, filter, view details, then **buy / borrow / claim** by listing type; track in My Deals; self-return, mark complete (auto-return on expiry); deal history |
| **UC-S1** | Sell Item | Seller | 2.3, 2.4, 2.7 | Post a listing (Sell / Lend / Giveaway), manage own listings, accept / decline / counter buyer requests, mark sold / lent / given, seller statistics |
| **UC-A1** | Administer Listings | Admin | 3.2, 3.7 | Review queue: approve or reject with a mandatory reason; edit any listing; add a listing on behalf of a seller; take down or delete with a reason |
| **UC-A2** | Administer Users | Admin | 3.3 | Search buyers and sellers; edit; deactivate / reactivate; permanently delete with a typed confirmation |
| **UC-A3** | Monitor Platform | Admin | 3.5, 3.8, Project Brief | Read-only oversight of all deals and all ratings; hide or restore an inappropriate rating; handle reported content |

### Per-actor view (5 each)

| Actor | Use cases |
|---|---|
| Buyer | UC-C1, UC-C2, UC-C3, UC-C4, UC-B1 |
| Seller | UC-C1, UC-C2, UC-C3, UC-C4, UC-S1 |
| Admin | UC-C1, UC-C2, UC-A1, UC-A2, UC-A3 |

---

## 3. Shared use cases

| ID | Shared by | Same core | Difference expressed inside the flow |
|---|---|---|---|
| UC-C1 | Buyer, Seller, Admin | Credential check, role match, session, password hashing | Buyer / Seller have a REGISTER activity and different registration fields; Admin has no register and edits a different field set |
| UC-C2 | Buyer, Seller, Admin | List, category filter, timestamp, read flag, jump | Category sets differ (e.g. Admin adds Submission / Moderation) |
| UC-C3 | Buyer, Seller | One thread per (buyer, listing) | Admin has no chat |
| UC-C4 | Buyer, Seller | One `Review` record and its lifecycle | Buyer submits; Seller reads, replies, reports |

On the diagram each shared use case is **one oval**, connected to every actor that takes part. In the specification section, each owner writes their own role view, titled `Manage Account (Buyer)` / `Manage Account (Admin)` and so on, with a line stating that the use case is shared.

---

## 4. Relationships between use cases

**None.** 0 `<<extend>>`, 0 `<<include>>`, 0 generalization.

Why: the variants that would otherwise need relationships are merged into the flows instead (R3), e.g. the three listing types are `If SELL / LEND / GIVEAWAY activity is selected` branches inside UC-B1, and the review prompt after a finished deal is a step inside UC-B1 that leads to UC-C4. Login is a **precondition** of every logged-in use case, not an `<<include>>`.

---

## 5. Task coverage matrix

| Task | UC | Task | UC | Task | UC |
|---|---|---|---|---|---|
| 1.1 Buyer registration | C1 | 2.1 Seller registration | C1 | 3.1 Admin login | C1 |
| 1.2 Buyer login | C1 | 2.2 Seller login | C1 | 3.2 Listing review | A1 |
| 1.3 Browse marketplace | B1 | 2.3 Create listing | S1 | 3.3 Manage users | A2 |
| 1.4 Offer / borrow / claim | B1 | 2.4 My listings | S1 | 3.4 Admin profile | C1 |
| 1.5 My deals | B1 | 2.5 Seller profile | C1 | 3.5 All deals record | A3 |
| 1.6 Buyer profile | C1 | 2.6 Seller notifications | C2 | 3.6 Admin notifications | C2 |
| 1.7 Buyer notifications | C2 | 2.7 Seller statistics | S1 | 3.7 Manage all listings | A1 |
| 1.8 Deal history | B1 | 2.8 Review handling | C4 | 3.8 Seller ratings overview | A3 |
| 1.9 Rate sellers | C4 | Chat (Brief) | C3 | Handle reports (Brief) | A3 |
| Favourites / following (Brief, unnumbered) | B1 step *(pending)* | Borrow auto-return & reminders | B1 / C2 flow steps | — | — |

All 28 numbered subtasks plus the Brief-only capabilities are covered.

---

## 6. Who writes which specification

| Owner | Specifications | Count |
|---|---|---|
| Jingren | UC-C1 (Buyer), UC-C2 (Buyer), UC-C3 (Buyer), UC-C4 (Buyer), UC-B1 | 5 |
| Wai Kin | UC-C1 (Seller), UC-C2 (Seller), UC-C3 (Seller), UC-C4 (Seller), UC-S1 | 5 |
| Linfeng | UC-C1 (Admin), UC-C2 (Admin), UC-A1, UC-A2, UC-A3 | 5 |

---

## 7. Open items

1. **Favourites / Bookmarks / Following** — listed as the 10th bullet of the Task 1 outline but has no numbered subsection. Either it becomes a step inside UC-B1 or it is declared out of scope with a written reason. Decide before writing UC-B1.
2. **Buyer-side reporting** — Task 3.6 mentions reported listings but Task 1 requires no buyer reporting entry point. Either accept seller-only reporting, or ask the TA.
3. **Admin "add user"** — the Project Brief says admins can add users; Task 3.3 does not. Ask the TA before adding an ADD activity to UC-A2.
