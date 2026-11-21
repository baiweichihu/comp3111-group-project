package com.hkust.marketplace;

import com.hkust.marketplace.models.NotificationCategory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// What these tests pin down (1.1.8, UC-C2 step 3): the vocabulary a notification carries and the
// four values of it an administrator reads.
//
// The enum is the one place where the three portals agree on what a notice is about, so a value
// added here without a decision on which board reads it would silently reach, or silently miss,
// the admin notification screen. Nothing here touches a database or JavaFX: the rules are the
// enum's own.
@DisplayName("NotificationCategory - the four categories an administrator reads")
class NotificationCategoryTest {

    @Test
    @DisplayName("Exactly four of the ten categories reach the admin board")
    void adminCategories_areTheFourTheAdminBoardReads() {
        // Expected: the four of UC-C2 step 3, and only those
        Set<NotificationCategory> expected = EnumSet.of(NotificationCategory.SUBMISSION,
                NotificationCategory.MODERATION, NotificationCategory.ACCOUNT,
                NotificationCategory.SYSTEM);
        assertEquals(10, NotificationCategory.values().length, "the vocabulary is closed at ten");
        assertEquals(expected, NotificationCategory.adminCategories());

        // Expected: the two ways of asking the same question agree for every value
        for (NotificationCategory category : NotificationCategory.values()) {
            assertEquals(expected.contains(category), category.reachesAdmin(), category.name());
        }
    }

    @Test
    @DisplayName("The categories the marketplace writes for one actor stay off the admin board")
    void categoriesOfTheTradingFlowNeverReachTheAdmin() {
        // Input: everything a buyer or a seller reads, none of which an administrator moderates
        List<NotificationCategory> trading = List.of(NotificationCategory.OFFER,
                NotificationCategory.CHAT, NotificationCategory.REMINDER,
                NotificationCategory.LISTING, NotificationCategory.RATING,
                NotificationCategory.DEAL);

        // Expected: 3.6.5 and 4.5.4, the board is not a copy of every notice in the database
        for (NotificationCategory category : trading) {
            assertFalse(category.reachesAdmin(), category.name());
        }
    }

    @Test
    @DisplayName("Every category has its own label, and the board's set cannot be changed")
    void labelsAreDistinctAndTheBoardSetIsUnmodifiable() {
        // Expected: a screen prints the label, so no value may be without one or share one
        Set<String> labels = new HashSet<>();
        for (NotificationCategory category : NotificationCategory.values()) {
            String label = category.getLabel();
            assertNotNull(label, category.name());
            assertFalse(label.isBlank(), category.name());
            assertTrue(labels.add(label), "two categories are labelled " + label);
        }

        // Expected: the set is read by the screens, so a caller cannot enlarge the board
        assertThrows(UnsupportedOperationException.class,
                () -> NotificationCategory.adminCategories().add(NotificationCategory.LISTING));
    }
}
