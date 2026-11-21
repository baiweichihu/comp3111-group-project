package com.hkust.marketplace;

import com.hkust.marketplace.db.Database;
import com.hkust.marketplace.db.SeedData;
import com.hkust.marketplace.db.SchemaInitializer;
import com.hkust.marketplace.models.Listing;
import com.hkust.marketplace.services.PhotoStore;
import com.hkust.marketplace.utils.SceneManager;
import javafx.application.Application;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.util.List;

/**
 * HKUST Marketplace - Main Application Entry Point.
 *
 * <p>Start-up opens the SQLite database, brings the schema up to date, fills a fresh database with
 * the demo data, wires the repositories and services, and points the FXML loader at the resulting
 * context (9.6.2). Every screen after that reads and writes the database rather than the in-memory
 * store the project used before.
 *
 * <p>The data file lives at {@code app/data/marketplace.db} and is excluded from git. Deleting the
 * {@code app/data} directory is the reset: the next start creates it again and seeds it, so the
 * demonstration data comes back.
 *
 * <p>The path below carries no {@code app} prefix because the working directory of both entry
 * points is the module directory: {@code mvnw javafx:run} starts the process there by default, and
 * the IDE run configuration of a Maven module uses the same directory. A prefix would resolve to
 * {@code app/app/data} under the command line and to {@code app/data} under the IDE, which puts the
 * runtime state in two places that this class cannot tell apart.
 */
public class MarketplaceApp extends Application {

    /**
     * Where the database file lives, relative to the module directory the app is started from.
     *
     * <p>Resolves to {@code app/data/marketplace.db} in the repository. Tests never reach this
     * constant; they open an in-memory database through {@code TestDatabase}.
     */
    private static final String DATABASE_PATH = "data/marketplace.db";

    private AppContext context;

    @Override
    public void start(Stage primaryStage) {
        if (!openDatabase()) {
            return;
        }
        SceneManager.init(primaryStage);
        SceneManager.setControllerFactory(context::controller);
        SceneManager.showWelcome();
        primaryStage.setTitle("HKUST Marketplace");
        primaryStage.setMinWidth(1100);
        primaryStage.setMinHeight(700);
        primaryStage.show();
    }

    /**
     * Opens, migrates, seeds and wires the database.
     *
     * <p>The four steps are ordered: a schema before rows, rows before services, services before any
     * screen. A failure at any of them stops start-up with a message rather than leaving a window
     * open over a database that cannot answer a query — which would show every screen as empty and
     * every sign-in as a wrong password.
     *
     * @return true when the context is ready and the window may be shown
     */
    private boolean openDatabase() {
        try {
            Database database = Database.open(DATABASE_PATH);
            new SchemaInitializer(database).migrate();
            SeedData.seedIfEmpty(database);
            context = AppContext.wire(database);
            removeOrphanPhotos();
            return true;
        } catch (RuntimeException e) {
            e.printStackTrace();
            Alert failure = new Alert(Alert.AlertType.ERROR,
                    "The marketplace database could not be opened.\n\n"
                            + DATABASE_PATH + "\n\n"
                            + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage())
                            + "\n\nDelete the data directory and start again.");
            failure.setHeaderText("Cannot start");
            failure.showAndWait();
            return false;
        }
    }

    /**
     * Drops photo directories that no listing claims (9.11.8).
     *
     * <p>Deleting a listing commits in the database before its files are removed (9.11.7), so a run
     * that ends between the two steps leaves a directory behind. The sweep reads the identifiers
     * that still exist and keeps the photo directory equal to what the database claims, rather than
     * letting leftovers accumulate across runs.
     *
     * <p>A failure here is not fatal: the screens work with a stale directory present, so the error
     * is printed and start-up continues.
     */
    private void removeOrphanPhotos() {
        try {
            List<String> liveIds = context.listingService().allListings().stream()
                    .map(Listing::getId)
                    .toList();
            PhotoStore.deleteOrphans(liveIds);
        } catch (RuntimeException notSwept) {
            notSwept.printStackTrace();
        }
    }

    /**
     * Closes the database so the run ends with the file merged rather than with a write-ahead log
     * beside it.
     */
    @Override
    public void stop() {
        if (context != null) {
            context.stop();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
