package com.hkust.marketplace.models;

import java.util.List;

/**
 * The fixed vocabularies the forms offer as drop-down choices.
 *
 * <p>Three fields of a listing are chosen from a closed list rather than typed: the meet-up
 * location, the category, and the condition. The lists are short, never edited by any actor, and
 * have no ordering or lookup requirement, so they are held as constants instead of getting a table
 * of their own. The listings table stores the chosen string verbatim, which is why the wording here
 * is also the wording that appears on screen.
 *
 * <p>Every list is unmodifiable and returned as-is; callers that need a mutable collection, such as
 * {@code ObservableList}, make their own copy.
 *
 * <p>The class is stateless and cannot be instantiated.
 */
public final class ReferenceData {

    /**
     * Meet-up points on and around campus, in the order the drop-down shows them.
     *
     * <p>The residential halls are listed individually because "Hall" alone was ambiguous in the
     * previous screens: two parties who picked it could still end up at different buildings.
     */
    public static final List<String> HKUST_LOCATIONS = List.of(
            "Academic Building (LG1)",
            "Library",
            "Student Centre",
            "Hall 1 Lobby",
            "Hall 2 Lobby",
            "Hall 3 Lobby",
            "Hall 4 Lobby",
            "Hall 5 Lobby",
            "Hall 6 Lobby",
            "Hall 7 Lobby",
            "Hall 8 Lobby",
            "Hall 9 Lobby",
            "UG Hall 1",
            "UG Hall 2",
            "North Gate",
            "South Gate",
            "Shaw Auditorium",
            "Coffee Shop (LG5)",
            "Sports Hall"
    );

    /**
     * Categories of a listing.
     *
     * <p>{@code Others} is last and is a value in its own right, not a placeholder, so a listing can
     * always be saved without inventing a category that does not exist.
     */
    public static final List<String> CATEGORIES = List.of(
            "Textbooks", "Electronics", "Furniture", "Clothing",
            "Stationery", "Sports Equipment", "Kitchenware", "Others"
    );

    /**
     * Condition of a listing, from the best to the worst.
     *
     * <p>The order matters for reading the drop-down; nothing else depends on it, and no screen
     * compares conditions with each other.
     */
    public static final List<String> CONDITIONS = List.of(
            "New", "Like New", "Used", "For Parts"
    );

    private ReferenceData() {
        // Utility class: no instances.
    }
}
