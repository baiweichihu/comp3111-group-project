# JavaDoc for the implemented tasks

Generated with:

```powershell
cd app
.\mvnw.cmd -o javadoc:javadoc
```

Result on 2026-11-26 (revision `c89b7c3`, the merge of PR #59 on `main`): **BUILD SUCCESS**, 217 HTML
pages written to `app/target/site/apidocs/`, starting at `index.html`.

The HTML is not committed: `target/` is build output and is ignored. It is regenerated from the
comments in the source, which is where the documentation actually lives.

`maven-javadoc-plugin` 3.6.3 is declared in `app/pom.xml` with `<release>17</release>` and no
`doclint` switch, so a comment with broken HTML fails the target instead of producing a warning. The
plugin is bound to no phase: `clean test` does not run it.

## What carries JavaDoc

Class-level and method-level documentation, in English, is present on every public type of the
following packages:

| Package | Contents documented |
|---|---|
| `services` | `AuthService`, `UserService`, `ListingService`, `DealService`, `ReviewService`, `ReportService`, `NotificationService`, `ChatService`, `PhotoStore`, `ServiceResult` — contracts, the rule each method applies, and what a refusal means |
| `validation` | `PasswordPolicy`, `UserValidator`, `ListingValidator`, `ReasonValidator` — each rule and the order they are decided in |
| `db` | `Database`, `SchemaInitializer`, `IdSequence`, `DataAccessException`, `SeedData` — including the transaction semantics callers rely on |
| `repository` / `repository.jdbc` | the nine repository interfaces and their implementations |
| `ui` | `DialogService`, `AdminTableModel`, `ChatPane` |
| `utils` | `PasswordHasher`, `SceneManager`, `SessionManager`, `AdminGuard`, `DealCsv` |
| `controllers.admin` | `AdminDashboardController` (one class, eight pages: why they live together, and the four conventions the screens follow), `AdminLoginController` |
| `controllers.seller` | `SellerDashboardController` (the seller's pages, and how each one reports what the services returned) |

## Known gap

Six classes still show only their member list in the generated pages, because they carry no
class-level description: `models` `ListingStatus`, `ListingType`, `Notification`, `Review`,
`UserRole`, and `controllers/WelcomeController`. They were left untouched; adding a description there
needs the agreement of whoever owns those files.

## How to see it without building

`activity2/README.md` records the two commands above. A screenshot of
`app/target/site/apidocs/index.html` can be taken from a local build if a picture is wanted for the
submission; the file is deliberately not part of this folder, so that the evidence does not go stale
against the code.
