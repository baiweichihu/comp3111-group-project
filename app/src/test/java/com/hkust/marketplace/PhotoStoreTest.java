package com.hkust.marketplace;

import com.hkust.marketplace.services.PhotoStore;
import com.hkust.marketplace.services.PhotoStoreException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The photo store of 9.11: copying, the relative path, replacement, removal and the start-up sweep.
 *
 * <p>Every case works in a temporary directory passed as the root, so no test reads or writes
 * {@code app/data/photos}. The chosen files are empty buffers of a given size: nothing in this
 * class reads the image content, so a real picture would add nothing but bytes.
 */
@DisplayName("The photo store copies, names and removes image files (9.11)")
class PhotoStoreTest {

    @TempDir
    Path photos;

    @TempDir
    Path sources;

    /**
     * Writes a file of the given size into the source directory.
     *
     * @param name  file name, extension included
     * @param bytes size in bytes
     * @return the file, ready to be passed to the store
     */
    private File source(String name, int bytes) throws IOException {
        Path file = sources.resolve(name);
        Files.write(file, new byte[bytes]);
        return file.toFile();
    }

    @Test
    @DisplayName("Saving copies the image and returns the relative path")
    void save_copiesAndReturnsTheRelativePath() throws IOException {
        File chosen = source("cover.png", 16);

        String path = PhotoStore.save(photos, chosen, "L101", 0);

        assertEquals("L101/0.png", path);
        assertTrue(Files.exists(photos.resolve("L101/0.png")));
        assertEquals(16, Files.size(photos.resolve("L101/0.png")));
        assertTrue(chosen.exists(), "the chosen file is copied, not moved");
    }

    @Test
    @DisplayName("A format outside the whitelist is refused")
    void save_refusesAFormatOutsideTheWhitelist() throws IOException {
        File chosen = source("animation.gif", 8);

        PhotoStoreException refused = assertThrows(PhotoStoreException.class,
                () -> PhotoStore.save(photos, chosen, "L101", 0));

        assertEquals("A photo must be a jpg, jpeg, png or webp file.", refused.getMessage());
        assertFalse(Files.exists(photos.resolve("L101")), "nothing is created for a refused file");
    }

    @Test
    @DisplayName("An image above the size limit is refused before it is copied")
    void save_refusesAnImageAboveTheSizeLimit() throws IOException {
        File chosen = source("huge.png", (int) PhotoStore.MAX_BYTES + 1);

        PhotoStoreException refused = assertThrows(PhotoStoreException.class,
                () -> PhotoStore.save(photos, chosen, "L101", 0));

        assertEquals("A photo must be 5 MB or smaller.", refused.getMessage());
        assertFalse(Files.exists(photos.resolve("L101/0.png")));
    }

    @Test
    @DisplayName("Replacing a photo in the same slot removes the earlier file")
    void save_replacesTheFileInTheSameSlot() throws IOException {
        PhotoStore.save(photos, source("first.png", 8), "L101", 0);

        String path = PhotoStore.save(photos, source("second.jpg", 8), "L101", 0);

        assertEquals("L101/0.jpg", path);
        assertFalse(Files.exists(photos.resolve("L101/0.png")), "the earlier picture is gone");
        assertTrue(Files.exists(photos.resolve("L101/0.jpg")));
    }

    @Test
    @DisplayName("A slot outside the six is refused")
    void save_refusesASlotOutsideTheSix() throws IOException {
        File chosen = source("cover.png", 8);

        assertThrows(PhotoStoreException.class, () -> PhotoStore.save(photos, chosen, "L101", 6));
        assertThrows(PhotoStoreException.class, () -> PhotoStore.save(photos, chosen, "L101", -1));
    }

    @Test
    @DisplayName("A listing identifier that could escape the directory is refused")
    void save_refusesAnIdentifierThatCouldEscapeTheDirectory() throws IOException {
        File chosen = source("cover.png", 8);

        assertThrows(PhotoStoreException.class, () -> PhotoStore.save(photos, chosen, "../evil", 0));
        assertThrows(PhotoStoreException.class, () -> PhotoStore.save(photos, chosen, "L/101", 0));
    }

    @Test
    @DisplayName("A stored path that points outside the root is refused")
    void resolve_refusesAPathOutsideTheRoot() {
        assertThrows(PhotoStoreException.class, () -> PhotoStore.resolve(photos, "../secrets.png"));
        assertNull(PhotoStore.resolve(photos, "  "), "a blank path has no file");
        assertEquals(photos.resolve("L101/0.png"), PhotoStore.resolve(photos, "L101/0.png"));
    }

    @Test
    @DisplayName("Deleting one photo removes the file and keeps its neighbours")
    void delete_removesOneFile() throws IOException {
        PhotoStore.save(photos, source("a.png", 8), "L101", 0);
        PhotoStore.save(photos, source("b.png", 8), "L101", 1);

        PhotoStore.delete(photos, "L101/0.png");

        assertFalse(Files.exists(photos.resolve("L101/0.png")));
        assertTrue(Files.exists(photos.resolve("L101/1.png")));
    }

    @Test
    @DisplayName("Deleting every photo takes only the directory of that listing")
    void deleteAll_takesOnlyTheDirectoryOfThatListing() throws IOException {
        PhotoStore.save(photos, source("a.png", 8), "L101", 0);
        PhotoStore.save(photos, source("b.png", 8), "L202", 0);

        PhotoStore.deleteAll(photos, "L101");

        assertFalse(Files.exists(photos.resolve("L101")));
        assertTrue(Files.exists(photos.resolve("L202/0.png")));
        PhotoStore.deleteAll(photos, "L999");
    }

    @Test
    @DisplayName("The sweep removes directories whose listing is gone")
    void deleteOrphans_removesDirectoriesWithoutAListing() throws IOException {
        PhotoStore.save(photos, source("a.png", 8), "L101", 0);
        PhotoStore.save(photos, source("b.png", 8), "L202", 0);

        int removed = PhotoStore.deleteOrphans(photos, List.of("L101"));

        assertEquals(1, removed);
        assertTrue(Files.exists(photos.resolve("L101/0.png")));
        assertFalse(Files.exists(photos.resolve("L202")));
    }

    @Test
    @DisplayName("The sweep does nothing when the photo directory does not exist yet")
    void deleteOrphans_toleratesAMissingRoot() {
        assertEquals(0, PhotoStore.deleteOrphans(photos.resolve("absent"), List.of("L101")));
    }
}
