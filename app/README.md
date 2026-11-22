# HKUST Marketplace — Frontend Demo / Skeleton

A complete **JavaFX + Maven** frontend-only demo of the HKUST Campus Marketplace platform.  
Designed as a **skeleton / starter code** for students to implement the full project requirements (backend, persistence, real business logic, etc.).

This is the application module of our COMP 3111 team repository and lives in `app/`; everything outside this folder is coursework documentation.

## Prerequisites

1. **JDK 17 or newer** (full JDK, not only JRE)
   - Download: https://adoptium.net/ (Temurin 17 or 21 recommended)
   - After install, open a **new** PowerShell and check:
     ```powershell
     java -version
     javac -version
     ```
   - Both commands must work. If `javac` is missing, you only have a JRE — install the JDK.

2. **Maven is optional** — this project includes the **Maven Wrapper** (`mvnw.cmd` on Windows).

## How to Run (Windows)

Open **PowerShell** or **Command Prompt** in the `app/` folder of this repository:

```powershell
.\mvnw.cmd clean javafx:run
```

First run downloads Maven automatically (needs internet). Then the app window should open.

### Alternative: if you already installed Maven and added it to PATH

```powershell
mvn clean javafx:run
```

### Run from IntelliJ IDEA

1. Open the project folder as a Maven project
2. Wait for dependencies to download
3. Open `MarketplaceApp.java` → right-click → **Run**

### Run from VS Code

1. Install **Extension Pack for Java**
2. Open the folder
3. Run `MarketplaceApp.java`

## Demo Credentials

| Role   | Username  | Password   |
|--------|-----------|------------|
| Admin  | `admin`   | `Admin123` |
| Buyer  | `alice`   | `password1`|
| Buyer  | `bob`     | `password1`|
| Seller | `charlie` | `password1`|
| Seller | `diana`   | `password1`|

## Password Rules

One policy decides whether a password may be accepted: both registration screens, the administrator
creating an account, and an administrator setting a password on an account or on its own all call
`validation/PasswordPolicy`. The rules are checked in this order and only the first failure is
reported, so the user corrects one thing at a time:

| Rule | Message shown |
|------|---------------|
| Not empty | `Password cannot be empty.` |
| At least 8 characters | `Password must be at least 8 characters.` |
| Contains an uppercase letter, a lowercase letter and a digit | `Password should contain uppercase, lowercase and a digit.` |

The two confirmation fields must match; that check belongs to the form that collects them, not to the
policy. Every password is stored only as a hash: `PBKDF2WithHmacSHA256`, 100,000 iterations over a
fresh random 16-byte salt, written as `pbkdf2$<iterations>$<Base64 salt>$<Base64 hash>` by
`utils/PasswordHasher`, which ships with the JDK and needs no third-party library.

The seeded buyer and seller accounts carry `password1`, which does **not** satisfy the rule: the seed
writes those rows directly instead of going through registration. `Admin123` does satisfy it.

## Features Implemented

### Shared
- Welcome screen with role selection (Buyer / Seller / Admin)
- HKUST branding (logo + colour palette: deep blue `#003974` + gold `#A68137`)
- Modern card-based UI, icons (Ikonli), consistent sidebars & top bars
- Persistent data in SQLite (see [Data storage](#data-storage))

### Buyer Portal
- Registration, Login, Browse Marketplace, Make Offer / Borrow / Claim
- My Deals, Deal History, Favourites (placeholder), Notifications, Profile

### Seller Portal
- Registration, Login, Create Listing, My Listings
- Seller Stats (charts), Reviews & Feedback, Notifications, Profile

### Admin Portal
- Login only (seeded), Listing Review (approve/reject)
- Manage Users, All Listings, All Deals, Seller Ratings, Notifications, Profile

## Project Structure

```
app/
├── mvnw / mvnw.cmd          ← Maven Wrapper (use these!)
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/hkust/marketplace/
    │   ├── MarketplaceApp.java
    │   ├── controllers/
    │   ├── models/
    │   └── utils/
    └── resources/
        ├── fxml/
        ├── css/styles.css
        └── images/hkust_logo.png
```

## Troubleshooting

### `mvn` is not recognized
Use the wrapper instead:
```powershell
.\mvnw.cmd clean javafx:run
```

### `java` / `javac` not recognized
Install JDK 17+ from https://adoptium.net/ and **restart the terminal**.  
Make sure the installer option “Add to PATH” was checked.

### Build fails with JavaFX / DISPLAY errors
You need a normal desktop session (not a headless server). On Windows this is usually fine.

### To see the real error
```powershell
.\mvnw.cmd clean javafx:run -e
```
Copy the lines that start with `Exception in thread` or `Caused by`.

## Data storage

The application keeps its data in one SQLite file at `app/data/marketplace.db`. The path is written
relative to this `app` directory, which is the working directory of both entry points:
`.\mvnw.cmd javafx:run` starts the process here, and so does the IDE run configuration of the Maven
module. On start it opens the file, brings the schema up to date, and fills a fresh database with the
demonstration data listed above; the file is excluded from git.

The layers are:

```
controllers → services → repository interfaces → JDBC implementations → SQLite
```

A controller holds no data of its own: it asks a service, and the service states the rules that
apply to more than one table (a takedown, an account deletion, a recalculation of a seller's
average). Writes that touch several tables run in one transaction, which is why a listing cannot be
left removed while one of its offers still waits on somebody.

**Photos.** The pictures of a listing are files beside the database, at
`app/data/photos/<listingId>/<position>.<ext>`, and `listing_photos.path` holds that relative path
rather than an absolute one, so the folder keeps working when the project is moved. The accepted
formats are jpg, jpeg, png and webp, at most 5 MB each and at most six per listing; the count comes
from the brief, the formats and the size limit are rules of this project. A seeded listing already
carries one picture: the five sample images in `src/main/resources/samples/` are copied into place
when a fresh database is filled, and their sources and licences are in the `README.md` beside them.

**Resetting.** Delete the `app/data` directory and start again; the next start recreates and seeds
it, so the demonstration accounts come back with the passwords listed above and so do the photos,
which live under the same directory. There is no migration step to run by hand: the schema version
is stored in the file itself. To keep the photos somewhere else — a scratch directory during a demo,
for instance — start with `-Dmarketplace.photo.dir=<directory>`.

## For Students — Next Steps

1. Photo upload: the file chooser and storage behind the six paths a listing may carry
2. Messaging between buyer and seller
3. Automatic return of borrowed items when the lending period ends
4. A deal state machine for completing and returning a trade from the interface

## Licence

Educational use — HKUST COMP project skeleton.
