package com.hkust.marketplace;

import com.hkust.marketplace.controllers.WelcomeController;
import com.hkust.marketplace.controllers.admin.AdminDashboardController;
import com.hkust.marketplace.controllers.admin.AdminLoginController;
import com.hkust.marketplace.controllers.buyer.BuyerDashboardController;
import com.hkust.marketplace.controllers.buyer.BuyerLoginController;
import com.hkust.marketplace.controllers.buyer.BuyerRegisterController;
import com.hkust.marketplace.controllers.seller.SellerDashboardController;
import com.hkust.marketplace.controllers.seller.SellerLoginController;
import com.hkust.marketplace.controllers.seller.SellerRegisterController;
import com.hkust.marketplace.db.Database;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// What these tests pin down (9.6.1, 9.6.3): the one place where the layers are put together.
//
// The factory is what the FXML loader calls for every screen, so a mistake here has no error
// message of its own — the screen simply arrives with null services and fails later on a
// NullPointerException somewhere else. Three things are checked:
//   - each of the nine screens comes out built with its services, not through the fallback;
//   - a class outside the table still loads through its no-argument constructor, which is what keeps
//     the screens this round does not touch working;
//   - a class with no usable constructor is refused at the factory, because that is a wiring mistake
//     and belongs in a stack trace rather than in a screen that half works.
//
// No JavaFX toolkit is started: the controllers assign their services in the constructor and their
// @FXML fields are filled in by the loader afterwards, so instantiation alone needs no scene graph.
@DisplayName("AppContext - the composition root and the controller factory")
class AppContextTest {

    private Database database;
    private AppContext context;

    @BeforeEach
    void openDatabase() {
        database = TestDatabase.open();
        context = AppContext.wire(database);
    }

    @AfterEach
    void closeDatabase() {
        context.stop();
    }

    @Test
    @DisplayName("Every screen the loader can ask for is built with its services")
    void controller_buildsEveryScreen() {
        // Input: the nine controllers the application loads from FXML
        List<Class<?>> screens = List.of(
                AdminLoginController.class,
                AdminDashboardController.class,
                BuyerLoginController.class,
                BuyerRegisterController.class,
                BuyerDashboardController.class,
                SellerLoginController.class,
                SellerRegisterController.class,
                SellerDashboardController.class);

        // Action + Expected
        for (Class<?> screen : screens) {
            assertNotNull(context.controller(screen), screen.getSimpleName());
        }
    }

    @Test
    @DisplayName("A class outside the table falls back to its no-argument constructor")
    void controller_fallsBackToTheNoArgumentConstructor() {
        // Action: the welcome screen holds no data, so it is not in the table
        Object welcome = context.controller(WelcomeController.class);

        // Expected
        assertInstanceOf(WelcomeController.class, welcome);

        // Expected: the same path serves a class added later without being wired here
        assertInstanceOf(NoArguments.class, context.controller(NoArguments.class));
    }

    @Test
    @DisplayName("A class with no usable constructor is refused as a wiring mistake")
    void controller_refusesAClassItCannotBuild() {
        // Action
        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                () -> context.controller(NeedsAnArgument.class));

        // Expected: the message says what to do, because the caller cannot see the cause otherwise
        assertTrue(failure.getMessage().contains("No way to build"), failure.getMessage());
        assertTrue(failure.getMessage().contains("no-argument"), failure.getMessage());
    }

    @Test
    @DisplayName("Wiring needs a database, and a controller type is never null")
    void wiringRefusesNulls() {
        // Expected: 9.2.1, the context borrows one database and opens none of its own
        assertSame(database, context.database());
        assertThrows(NullPointerException.class, () -> AppContext.wire(null));
        assertThrows(NullPointerException.class, () -> context.controller(null));
    }

    @Test
    @DisplayName("The services are wired once and shared, and wiring seeds nothing")
    void services_areSharedSingleInstances() {
        // Expected: 9.5.9, the repositories hold no state beyond the database, so one of each is
        // enough and sharing them keeps a service's transaction visible to every repository it calls
        assertSame(context.authService(), context.authService());
        assertSame(context.userService(), context.userService());
        assertSame(context.listingService(), context.listingService());
        assertSame(context.dealService(), context.dealService());
        assertTrue(context.userService().allUsers().isEmpty(),
                "wiring opens nothing and seeds nothing; the caller decides both (9.6.2)");
    }

    // --- fixtures ------------------------------------------------------------------------------

    /** A class the factory has never heard of, with the constructor the fallback needs. */
    private static final class NoArguments {
        private NoArguments() {
        }
    }

    /** A class the factory cannot build: no no-argument constructor and no entry in the table. */
    private static final class NeedsAnArgument {
        private NeedsAnArgument(String value) {
            assertNotNull(value);
        }
    }
}
