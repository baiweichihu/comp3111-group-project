# Data Layer Implementation Record

This document records how the data layer of the HKUST Marketplace application is implemented:
what each part does, which decisions were taken while building it, and what the current test and
coverage figures are. It is the detailed counterpart of the task list; the task list itself holds
only the item numbers and the status of each item.

The data layer replaces an earlier in-memory store that held every record in a static singleton.
That store was acceptable for a skeleton whose screens had no backend, and it is not acceptable for
a delivery that the teaching assistants run locally: the brief asks for backend functionality linked
to a database, and the reply of 2026-11-04 states the same in writing. The reply is kept in `docs/`
at the repository root as `ta-reply-data-layer-2026-11-04.pdf`.

The shape that replaced it is one direction of dependency:

```
controllers → services → repository interfaces → JDBC implementations → SQLite
```

A controller holds no data. A service states the rules that reach more than one table and owns the
transaction boundaries. A repository reads and writes one table and decides nothing.

## 1. Dependencies and build

- `org.xerial:sqlite-jdbc:3.54.1.0` is the one added dependency. The version is the latest stable
  release on Maven Central at the time of writing (29 October 2026), not the 3.46.0.0 recorded in
  the earlier notes. Both an online fetch and an offline rebuild succeed.
- `source`/`target` were replaced by `<release>17</release>` in both the property and the
  `maven-compiler-plugin` configuration. The two forms cannot coexist. Pinning the API surface at
  compile time blocks Java 18+ methods such as `List.getFirst()`, which would otherwise compile and
  then fail at run time on a JDK 17 machine.
- `.gitignore` excludes `app/data/`, `*.db`, `*.db-wal` and `*.db-shm`. The database file is a
  run-time artifact.
- The first build after adding a dependency must run without `-o`; later builds may stay offline.

## 2. Database infrastructure

Four classes make up `db`, plus the seed writer described in section 7.

| Class | Responsibility |
|---|---|
| `Database` | Holds one JDBC URL and one connection. `open(path)` creates the parent directory, `openUrl(jdbcUrl)` is used by tests for an in-memory database, `close()` ends the run, `connection()` and `currentConnection()` hand out the connection, `inTransaction(TransactionWork)` brackets a unit of work. Both pragmas are set on open: `foreign_keys = ON`, which SQLite needs because it is off by default and the `REFERENCES` clauses would otherwise do nothing, and `journal_mode = WAL`. There is no static singleton, so a test can open a database of its own. |
| `Database.TransactionWork` | A nested functional interface, `void run(Connection) throws SQLException`. It does not occupy a file of its own. Declaring the checked exception keeps repositories free of a `try`/`catch` on every statement: the boundary converts it once. |
| `DataAccessException` | Extends `RuntimeException` and carries the driver's own wording, so a screen can print "what the program was doing: what the driver said". |
| `SchemaInitializer` | Creates the tables and indexes, one private method per table called from `createVersionOne`, and records the version in `PRAGMA user_version`. `migrate()` is idempotent and refuses a file written by a newer build. |
| `IdSequence` | Allocates the readable identifiers the demonstration data and the screenshots use: `L101` for listings, `D501` for deals, `N1` for notifications, `R1` for reviews, `O1` for offers, `U1` for users, `RP1` for reports, `AU1` for audit entries. |

Transaction semantics, because the services rely on them:

- `inTransaction` re-entered joins the outer transaction on the same connection. A failure inside an
  inner call rolls back with the outer one. This is what allows one service to call another
  service's write method.
- `SQLException` at the boundary becomes a `DataAccessException`. Any other runtime exception rolls
  the transaction back and is rethrown unchanged, so a validation failure is not mislabelled as a
  data access failure.
- A version number taken inside a rolled-back transaction is released again, so a refused operation
  does not consume an identifier.

`PRAGMA user_version` cannot be bound as a parameter; the value is concatenated from the class
constant. The statement is transactional, so a failed migration leaves the version where it was and
the step runs again on the next start.

## 3. Tables

Ten tables: `users`, `listings`, `listing_photos`, `deals`, `offers`, `reviews`, `notifications`,
`listing_reports`, `audit_entries`, `id_sequence`. Fourteen indexes, plus one partial unique index.

`offers` and `audit_entries` are not in the original seven-table list. `offers` is the source for the
takedown of a listing (BR-23), for the deletion check on an account (3.3.9) and for the detail view
of a listing (3.7.4). `audit_entries` is where the audit entry the admin portal already wrote is
stored (3.3.8).

### Keys and constraints

- The only foreign key in the database is `listing_photos → listings ON DELETE CASCADE`. The other
  tables deliberately have none: `listings`, `deals` and `reviews` keep their rows after an account
  is deleted (BR-27), and `audit_entries.target` names a record that has just been deleted.
  `notifications` and `listing_reports` could cascade with an account, but they do not: the deletion
  order is decided by the transaction of the service, and cascading a report would remove other
  buyers' reports about the same listing.
- `listing_reports` carries the partial unique index `(listing_id, buyer_id) WHERE status = 'OPEN'`,
  which is BR-13. `buyer_id` is therefore `NOT NULL`: SQLite treats every NULL as distinct, so a
  nullable key would let the same buyer open a second report (the first round of tests did exactly
  that).
- The column for the condition of an item is named `item_condition`, which avoids reading `condition`
  next to a `CHECK` on the same row.
- `status` columns carry a `CHECK` listing the names of the enumeration they store, so a typo cannot
  create a value no filter matches. The same holds for `users.role`, `listings.type`,
  `deals.deal_type` and `notifications.category`.
- The field rules that depend on the listing type — a sale needs a price, a lend needs a lending
  period — are not in the DDL. They live in `ListingValidator`, because the form has to report them
  field by field and a rule kept in two places drifts.
- `reviews.deal_id` is present and nullable (3.8.3). `reviews.listing_id` is not added: the listing
  title still shows through the stored text column, and the current status of the listing is not
  available from a review.

### Storage conventions

- Timestamps and dates are stored as ISO-8601 text (`LocalDateTime.toString()` /
  `LocalDate.toString()`) and parsed back. The conversion exists in one place, the row mappers, so
  whatever is written can be read.
- Booleans are stored as `INTEGER 0/1` with `CHECK (x IN (0, 1))`: five columns (`users.active`,
  `listings.created_by_admin`, `deals.rated`, `reviews.hidden`, `notifications.is_read`).
- Enumerations are stored by `name()` and read back with `valueOf`: seven columns.

### Identifier and username

`users.id` is the key records are related by; `username` is the login name and a display label. The
three record tables store both: the identifier is what "the records one account owns" is queried by,
the text is what still displays after the account is deleted (BR-27).

The reason is that BR-27 allows a username to be registered again. Related by username, a new
account with the same name would inherit the listings, finished deals and reviews left by the deleted
one. `listing_reports.buyer_id` is the only identifier that must be present, because it is the key of
BR-13; the rest are nullable, which lets a historical row be stored before its model carries an
identifier.

## 4. Repositories

Eight interfaces in `repository` and eight JDBC implementations in `repository.jdbc`, over one
package-private base class `JdbcRepository`.

| Interface | Reads and writes |
|---|---|
| `UserRepository` | `usernameExists`, `findByUsername`, `findById`, `getAllUsers`, `getUsersByRole`, `countAllUsers`, `insert`, `update`, `removeById` |
| `ListingRepository` | every listing, live listings, pending listings, listings of one seller with counts by status, the multi-condition filter, `findById`, `insert`, `update`, `removeById`, `incrementViewCount`; photos belong here rather than to an aggregate of their own |
| `DealRepository` | every deal, deals of a buyer, deals of an account on either side, finished count, the multi-condition filter, `getDealsForListingId`, `findById`, `insert`, `update` |
| `OfferRepository` | every offer, offers of a listing, the ones still waiting, offers of an account on either side, `findById`, `insert`, `update`, `removeForUserId` |
| `ReviewRepository` | every review, the reviews of a seller excluding hidden ones, the same including hidden ones (BR-28), reviews written by a buyer, the filter, `findById`, `insert`, `update` |
| `NotificationRepository` | one account's notifications with an optional category, `findById`, `countUnread`, `insert`, `markRead`, `markAllRead`, `removeFor` |
| `ReportRepository` | open reports, reports of a listing, counts, `hasOpenReport(buyerId, listingId)`, `findById`, `insert`, `update` |
| `AuditRepository` | `getAllEntries`, `insert`; append-only, with no update or delete |

Conventions:

- `JdbcRepository` holds the `Database` and the `IdSequence` and provides `query`, `queryOne`,
  `count` and `update`, plus the column conversions. The conversions sit in one place so that
  "whoever wrote the ISO-8601 text can read it back" holds.
- Statements are prepared on `Database.currentConnection()`, so a repository method called inside a
  service transaction joins that transaction without knowing about it.
- An identifier is allocated inside `insert`; the caller does not reserve one first.
- `update` locates a row by identifier only and throws `DataAccessException` when it touches nothing,
  rather than returning silently.
- `JdbcListingRepository` fetches the photos of a whole page with one `IN (...)` query and groups
  them afterwards, instead of one query per listing. Writing a listing and its photos happens in one
  transaction.
- The three multi-condition filters (3.5, 3.7, 3.8) build their `WHERE` clause condition by
  condition, with every value still bound as a parameter. Date ranges compare `substr(created_at, 1, 10)`,
  that is the calendar date, so "up to this day" includes the last day rather than stopping at its
  midnight.
- `UserRepository` and `NotificationRepository` are located by `username`: for the first, the name is
  the login name (1.2.3); for the second, the recipient can only be an account name and the board is
  removed with the account.
- A listing is never returned without its photos, in list queries as well as single reads.

Where each member of the removed in-memory store went:

| Removed member | New home |
|---|---|
| `usernameExists`, `findUser`, `getAllUsers`, `getUsersByRole` | `UserRepository` |
| `registerUser` | `UserRepository.insert(User)`; the business meaning of registering lives in `UserService` |
| the listing reads and writes, including the pending and live queries | `ListingRepository` |
| the deal reads and writes | `DealRepository` |
| the review reads and writes | `ReviewRepository` |
| `addNotification`, `getNotificationsFor` | `NotificationRepository` |
| `HKUST_LOCATIONS`, `CATEGORIES`, `CONDITIONS` | `models.ReferenceData`, static constants with no database behind them |
| `checkPasswordStrength` | `validation.PasswordPolicy` |
| `getInstance()` | removed; `AppContext` does the wiring |

Cross-table actions — a takedown, a deletion of an account — are not in a repository. They belong to
the service that owns the rule.

## 5. Services

`AppContext` is the composition root. It builds eight repositories and eight services over one open
database, hands out controllers through `controller(Class)`, and closes the database in `stop()`.
There is no static singleton in the data layer.

| Service | Rules it owns |
|---|---|
| `AuthService` | The sign-in decision for the three portals. Its dependency is narrowed to `AccountLookup`, which holds only `findByUsername`; `UserRepository` extends that interface, so wiring passes the repository, and a test may pass a lambda. |
| `UserService` | Creation (BR-2, BR-3, BR-18), editing (BR-26), deactivation and reactivation (BR-20), the deletion blockers (BR-27), and the deletion transaction (audit entry, notifications, offers, account). |
| `ListingService` | Submission for review, approval and rejection (BR-19, BR-20), an entry written on a seller's behalf (BR-22), edits (BR-21), the takedown with its consequences (BR-23, BR-29), the blockers and the permanent deletion (BR-24), and the seller's own withdrawal. |
| `ReviewService` | Hiding and restoring a review (BR-28) and recalculating the seller's average (1.2.13). |
| `NotificationService` | Sending with an optional target record, filtering by category, the unread count, marking read, and removing one account's board. |
| `ReportService` | Filing a report (BR-13), dismissing it, and acting on a reported listing. |
| `DealService` | Reads only: every deal, the deals of an account, the deals of a listing, the finished count, `find`. Completing and returning a trade are not implemented in this round, because the screens that perform them do not exist yet. |

Two rules hold across all of them:

- **A refusal is a return value, not an exception.** `ServiceResult.ok()` / `refused(String)` /
  `refused(List<String>)`; `isSuccess()`, `getMessage()` (the first sentence), `getMessages()`. The
  sentence BR-20 asks for — "the record is in such a state" — is the refusal itself. Exceptions are
  kept for real faults (`DataAccessException`).
- **A write that spans tables runs in one `Database.inTransaction`**: a takedown (listing, offers,
  deals, reports), an account deletion (audit entry, notifications, offers, account), hiding or
  restoring a review (review and the seller's average). A business refusal is decided before the
  transaction opens; the transaction holds writes only.

Field validation is delegated to four classes and never restated in a service:
`validation.PasswordPolicy` (BR-1), `UserValidator` (BR-3), `ListingValidator` (BR-14, BR-8, BR-21),
`ReasonValidator` (BR-19, 500 characters). No JavaFX type appears in `services`.

`AdminAuthService` existed during this work as a thin static wrapper over `AuthService`, while the
FXML controllers had no injection point. Once the controller factory of section 6 existed it was
deleted together with the in-memory store.

## 6. Controllers and start-up

- `MarketplaceApp.start()` runs four steps: `Database.open("app/data/marketplace.db")`, then
  `SchemaInitializer.migrate()`, then `SeedData.seedIfEmpty()`, then `AppContext.wire(database)`. It
  then sets the controller factory, and `stop()` closes the database. A failure prints the stack
  trace, shows an error dialog and does not open the main window.
- `AppContext.controller(Class)` builds the eight screens that hold data with their services, falls
  back to the no-argument constructor for a class it does not know — `WelcomeController` takes that
  path, since it holds no data — and throws `IllegalArgumentException` when neither applies.
  `SceneManager.setControllerFactory` must be called **before** `load()`; set afterwards, the load
  still uses the no-argument constructor and reports nothing.
- Every injected controller keeps its no-argument constructor. Without it, `FXMLLoader` throws
  `InstantiationException` whenever the factory is not set.
- `AdminDashboardController` (1260 lines, 36 calls to the old singleton) now holds six services. Every
  decision — approve, reject, deactivate, edit an account, create an account, delete an account, hide
  or restore a review, delete a listing — calls a service and prints the returned sentence.
- Six files owned by other members were changed with the agreement of the team leader, and only in
  how they obtain data: the two login controllers, the two registration controllers and the two
  dashboards. The login controllers previously compared the stored hash against the typed password
  directly, which could not succeed; they now call `AuthService`. Their business logic is unchanged.
- `DummyDataService` and `AdminAuthService` are deleted, and no screen refers to either.

## 7. Seed data

`SeedData.seedIfEmpty(Database)` writes the demonstration data when `users` is empty, so a restart
does not duplicate it, and nothing else writes default rows.

The contents are the five accounts, five listings, one deal, four notifications and one review the
in-memory store held, with the same identifiers and states (`U1..U5`, `L101..L105`, `D501`, `N1..N4`,
`R1`). The identifiers follow the insert order, because `IdSequence` hands out one number per call, so
reordering the seed renames every record and the screenshots stop matching. Accounts are written
with a plain password and hashed on the way in; the row holds the hash.

One inconsistency is left in the seed on purpose: the stored average of the seller is recomputed from
the single five-star review by `ReviewService`, so the screen shows 5.0 over one review rather than
the 4.7 over twelve that the design note quotes. Writing the average directly would keep the old
figures and skip the recalculation.

## 8. Models

- `DealStatus` (`IN_PROGRESS`, `COMPLETED`, `RETURNED`, `CANCELLED`, each with a label) and
  `ListingReport` with `ListingReportStatus` (`OPEN`, `DISMISSED`, `ACTIONED`) were added; the free
  string `"Accepted"` for a settled deal is gone and the database refuses it.
- `User` gained `id`; `Listing` gained `sellerId`, `removedReason`, `removedAt`, `removedBy`,
  `createdByAdmin`, `createdBy`; `Deal` gained `buyerId` and `sellerId`; `Review` gained `sellerId`,
  `buyerId`, `dealId`, `hiddenReason`, `hiddenAt`, `hiddenBy`; `Offer` gained `buyerId` and
  `sellerId`; `Notification` gained `targetType` and `targetId`.
- `User.setRawPassword(String)` hashes, and the profile and password flows go through it. A `User`
  read from the database is built with `new User()` and `setPasswordHash(stored)`; passing the stored
  hash through the constructor would hash it a second time, and the account could never sign in.
- The comment cleanup removed the wording left from the skeleton stage in `User`, `Listing` and
  `SessionManager`; comments describe what the code does now. The buyer and seller controllers still
  contain placeholder wording for entries that are not implemented (favourites, the seller's edit
  form, the buyer's offer submission). Those strings belong to the unimplemented features and to
  files owned by other members, so they were left as they are.

## 9. Tests and coverage

`.\mvnw.cmd -o test` runs 126 cases, all passing.

| Test class | Cases | What it fixes |
|---|---|---|
| `DatabaseTest` | 19 | Pragmas take effect; a transaction commits and rolls back on both a failed statement and a business failure; a nested call joins the outer transaction; identifiers keep their prefixes and a number taken in a rolled-back transaction is released; migration is idempotent and refuses a newer file; the table constraints refuse bad rows (duplicate username, unknown role, status, kind or category, a negative price, a rating outside one to five, a seventh photo, a photo outliving its listing, a second open report from the same buyer) |
| `RepositoryTest` | 19 | Round trips of every aggregate, enumerations, booleans and both kinds of timestamp included; a stored hash is not hashed again on the way out; photos come back in order and an edit replaces the set; the filters combine with AND; the two review reads differ by the hidden reviews; the offer lifecycle; `getDealsFiltered` over seven optional conditions with both date ends inclusive; an absent identifier is answered without a query; a failure after two writes takes both back |
| `ServiceLayerTest` | 23 | A takedown settles offers, deals and reports and notifies the parties; deleting an account is refused while a record blocks it and otherwise removes the account, its board and its offers and writes the audit entry; hiding and restoring a review recalculates the average; the refusals of BR-13, BR-19, BR-20, BR-22, BR-24; submission for review, withdrawal by the seller with its three refusals, and the two read services |
| `UserServiceTest` | 9 | An edit keeps the stored password when none is typed, refuses each field with its own sentence, and stores a new password the account can sign in with; the administrator's own profile; deactivating and activating twice; an unknown account; the blockers in a fixed order and settled records blocking nothing; a deletion that needs the exact username |
| `ValidationTest` | 12 | The four validators, sentence by sentence: the order of the password rules, the 500-character boundary, a price of at most two decimals, a lending period of at least one day, six photos, a form that reports every failed field at once |
| `AuthServiceTest` | 11 | The sign-in decision: an unknown user and a wrong password share one message, the role is checked after the password, the inactive check comes last, and names match regardless of case and surrounding spaces |
| `AdminPortalDataTest` | 12 | The figures the admin screens print, over the seed data: five accounts, four live listings, the pending queue, the counts per status |
| `SeedDataTest` | 4 | Seeding twice does not duplicate; the identifiers are the documented ones; a seeded account signs in; the related rows are written |
| `PasswordHasherTest` | 7 | The hash is not reversible, and verification accepts the right password only |
| `AppContextTest` | 5 | Every screen is built with its services; a class outside the table falls back to its no-argument constructor; a class with no usable constructor fails at the factory; wiring needs a database and seeds nothing |
| `SessionManagerTest` | 5 | An empty session admits nobody; the three roles are exclusive; signing out clears the session |

Branch coverage, read from `target/site/jacoco/jacoco.csv` after the test run:

| Package | Covered / total | Percentage |
|---|---|---|
| `validation` | 57 / 58 | 98.3% |
| `utils` | 48 / 60 | 80.0% |
| `db` | 23 / 32 | 71.9% |
| `services` | 192 / 278 | 69.1% |
| `repository.jdbc` | 144 / 210 | 68.6% |
| `AppContext`, `MarketplaceApp` | 16 / 22 | 72.7% |
| `models` | 14 / 23 | 60.9% |
| `controllers.*` and `ui` | 0 / 487 | 0% |
| **without the interface layer** | **478 / 661** | **72.3%** |
| whole project | 494 / 1188 | 41.6% |

Two decisions about the figures:

- **The interface layer is not covered by automated tests.** `AdminDashboardController` alone holds
  352 branches, and reaching them means starting a JavaFX toolkit and simulating clicks. The cost
  and the fragility of such tests are out of proportion to what they would prove. Excluding
  `controllers/**`, `MarketplaceApp` and `ui/**` in the JaCoCo configuration would make the reported
  figure match the part that can be tested, which is 72.3%; that is a build configuration decision
  and has not been taken yet.
- **The remaining `models` branches are not covered on purpose.** They are getters and labels, and a
  test for them would raise a number without checking a rule.

No unit test was bought by changing production code: every case uses an existing constructor or an
existing static method.

## 10. Documentation

`app/README.md` has a "Data storage" section: the file the application writes, the five layers, how
to reset a database by deleting `app/data`, and the demonstration accounts listed under the demo
credentials. `/README.md` and `activity2/README.md` point at it.

The sprint plan carries the refactor as one row, `9.0`, in `activity2/plan/burndown.csv` and in
`activity2/plan/gantt-chart.csv`: six hours, 4 and 5 November, finished. The row is numbered outside
the 25 subtasks of the brief because the work comes from the reply of 4 November rather than from
the brief itself; the backlog section of `activity2/README.md` says so.

## 11. Open items

- The access rules of 2.2 (`AdminGuard`, the `active` check at each entry point) are not implemented.
  A service entry point does not verify that the caller is an administrator, so the screens must
  ensure that only a signed-in administrator reaches a write method.
- `DealService` reads only; the trade state machine of BR-8 to BR-11 is not implemented, because the
  buyer and seller screens that drive it are not implemented.
- Settling the seller average of the seed data (section 7) is still open: keep the recomputed 5.0, or
  write 4.7 / 12 directly.
- The buyer and seller controllers still show placeholder wording for the entries that do not exist
  yet (favourites, the seller's edit form, the buyer's offer submission). Removing the wording
  without implementing the feature would make the entry look available.
