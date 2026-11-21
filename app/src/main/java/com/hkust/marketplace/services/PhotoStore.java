package com.hkust.marketplace.services;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The image files behind a listing (9.11).
 *
 * <p>{@code listing_photos} holds one row per (listing, position) with a path, and the database is
 * the only place that knows which photos a listing has. This class owns the other half — the files
 * on disk. {@link #save} copies a chosen image to
 * {@code app/data/photos/<listingId>/<position>.<ext>} and returns the relative path
 * {@code <listingId>/<position>.<ext>} to be written into that row.
 *
 * <p>The path stored is relative on purpose. An absolute path stops working the moment the project
 * directory moves, and the demo database is carried between machines; the row keeps only what is
 * needed to find the file again from {@link #ROOT}.
 *
 * <p>The directory shape follows 9.3.3 rather than inventing one: a photo has no identity of its
 * own, it is the nth picture of one listing, so the file is named after the position and no photo
 * identifier exists. There is no account level either — the listing identifier already decides the
 * owner, and an account level would go stale when a listing is written on a seller's behalf or when
 * an account is deleted while its listings stay (BR-27).
 *
 * <p>The format whitelist and the size limit are rules of this project, not of the brief: the brief
 * asks for "up to six photos" and says nothing about either. They live here rather than in a file
 * chooser because a chooser's extension filter can be bypassed by picking "All files", and a rule
 * that only exists inside a dialog cannot be tested.
 *
 * <p>The six-photo cap is <em>not</em> repeated here. It is already judged by
 * {@code ListingValidator} and enforced by {@code CHECK (position BETWEEN 0 AND 5)}; a third copy
 * would only give the two existing ones a chance to disagree. What this class does check is that a
 * single position lies inside those six slots, because a file cannot be named after a slot that
 * does not exist.
 *
 * <p>Nothing is cached and every method is static, so a file replaced on disk is picked up the next
 * time it is resolved. The class cannot be instantiated.
 */
public final class PhotoStore {

    /**
     * Root of every stored photo, relative to the module directory the application is started from.
     *
     * <p>The prefix is the one the database file uses ({@code data/marketplace.db}), so the photos
     * always sit beside the database and deleting the {@code app/data} directory clears both. The
     * two paths must keep the same anchor: if one gains an {@code app} prefix and the other does
     * not, the photos end up in a different tree than the rows that name them.
     */
    public static final Path ROOT = Paths.get("data", "photos");

    /** System property that moves the photo directory off the default, for a test or a demo run. */
    public static final String ROOT_PROPERTY = "marketplace.photo.dir";

    /** How many photos one listing may carry; the same number as {@code ListingValidator} (2.1.1). */
    public static final int MAX_PHOTOS = 6;

    /** Largest accepted image file, in bytes. A rule of this project, not of the brief (9.11.5). */
    public static final long MAX_BYTES = 5L * 1024 * 1024;

    /* JavaFX reads these four without a converter, so accepting them costs no extra dependency. */
    private static final List<String> ALLOWED_EXTENSIONS = List.of("jpg", "jpeg", "png", "webp");

    /* A listing identifier becomes a directory name, so it is restricted to what cannot escape the
     * root or be read as a path of its own. The identifiers the database issues ("L101") pass. */
    private static final Pattern LISTING_ID = Pattern.compile("[A-Za-z0-9_-]{1,40}");

    private PhotoStore() {
        // Utility class: no instances.
    }

    /**
     * The directory photos are read from and written to.
     *
     * <p>{@link #ROOT} unless {@link #ROOT_PROPERTY} names another directory. The property exists so
     * that a run can be pointed at a scratch directory without touching the demonstration photos.
     *
     * @return the photo directory, relative unless the property made it absolute
     */
    public static Path root() {
        String configured = System.getProperty(ROOT_PROPERTY);
        return configured == null || configured.isBlank() ? ROOT : Paths.get(configured);
    }

    /**
     * Copies one chosen image into the photo directory and returns the path to store.
     *
     * <p>The copy is a real copy, not a move: the file the user picked stays where it was, which is
     * what someone choosing a photo from their pictures folder expects.
     *
     * <p>A file already stored at the same position is replaced. The old one is removed first even
     * when the extension differs, so replacing {@code 0.png} with a jpg does not leave both behind.
     *
     * @param source    the chosen image; must exist and carry one of the allowed extensions
     * @param listingId the listing the photo belongs to; becomes the directory name
     * @param position  the slot, 0 to {@link #MAX_PHOTOS} - 1
     * @return the relative path to store in {@code listing_photos.path}, never absolute
     * @throws PhotoStoreException when the file is missing, of the wrong format, too large, or
     *                             cannot be copied
     */
    public static String save(File source, String listingId, int position) {
        return save(root(), source, listingId, position);
    }

    /**
     * Same as {@link #save(File, String, int)} with the root given explicitly.
     *
     * <p>The overload exists so that a test can work in a temporary directory and so that a future
     * caller which keeps its photos elsewhere does not have to change this class.
     *
     * @param root      directory that plays the role of {@link #ROOT}
     * @param source    the chosen image
     * @param listingId the listing the photo belongs to
     * @param position  the slot, 0 to {@link #MAX_PHOTOS} - 1
     * @return the relative path to store
     * @throws PhotoStoreException when the file cannot be accepted or copied
     */
    public static String save(Path root, File source, String listingId, int position) {
        requiredListingId(listingId);
        requiredPosition(position);
        if (source == null) {
            throw new PhotoStoreException("Choose a photo file first.");
        }
        if (!source.isFile()) {
            throw new PhotoStoreException("The chosen photo could not be read.");
        }

        String extension = extensionOf(source.getName());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new PhotoStoreException("A photo must be a jpg, jpeg, png or webp file.");
        }

        long size;
        try {
            size = Files.size(source.toPath());
        } catch (IOException unreadable) {
            throw new PhotoStoreException("The chosen photo could not be read.", unreadable);
        }
        /* Judged before the copy, so an oversized file never lands in the photo directory and has to
         * be cleaned up afterwards. */
        if (size > MAX_BYTES) {
            throw new PhotoStoreException("A photo must be 5 MB or smaller.");
        }

        Path directory = root.resolve(listingId);
        try {
            Files.createDirectories(directory);
            removeAtPosition(directory, position);
            Files.copy(source.toPath(), directory.resolve(position + "." + extension),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException notCopied) {
            throw new PhotoStoreException("The photo could not be saved.", notCopied);
        }
        return listingId + "/" + position + "." + extension;
    }

    /**
     * Turns a stored path into a file that can be read.
     *
     * <p>The result is checked to lie inside the root after normalisation, so a row that somehow
     * holds {@code ../secrets.png} cannot be used to read outside the photo directory.
     *
     * @param relativePath the value from {@code listing_photos.path}
     * @return the file inside {@link #ROOT}, or null when the path is null or blank
     * @throws PhotoStoreException when the path points outside the root
     */
    public static Path resolve(String relativePath) {
        return resolve(root(), relativePath);
    }

    /**
     * Same as {@link #resolve(String)} with the root given explicitly.
     *
     * @param root         directory that plays the role of {@link #ROOT}
     * @param relativePath the value from {@code listing_photos.path}
     * @return the file inside {@code root}, or null when the path is null or blank
     * @throws PhotoStoreException when the path points outside {@code root}
     */
    public static Path resolve(Path root, String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return null;
        }
        Path base = root.toAbsolutePath().normalize();
        Path candidate = base.resolve(relativePath).normalize();
        if (!candidate.startsWith(base)) {
            throw new PhotoStoreException("The stored photo path is outside the photo directory.");
        }
        return candidate;
    }

    /**
     * Removes one stored photo.
     *
     * <p>A path that is already gone is not an error: the row may outlive the file when someone
     * clears the directory by hand.
     *
     * @param relativePath the value from {@code listing_photos.path}
     * @throws PhotoStoreException when the file exists but cannot be removed
     */
    public static void delete(String relativePath) {
        delete(root(), relativePath);
    }

    /**
     * Same as {@link #delete(String)} with the root given explicitly.
     *
     * @param root         directory that plays the role of {@link #ROOT}
     * @param relativePath the value from {@code listing_photos.path}
     * @throws PhotoStoreException when the file exists but cannot be removed
     */
    public static void delete(Path root, String relativePath) {
        Path file = resolve(root, relativePath);
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException notRemoved) {
            throw new PhotoStoreException("The photo could not be removed.", notRemoved);
        }
    }

    /**
     * Removes every photo of one listing, directory included.
     *
     * <p>Called after a permanent deletion commits (9.11.7). The directory carries the listing
     * identifier as its name, so deleting a listing that never had a photo is a no-op.
     *
     * @param listingId the listing whose photos are to go
     * @throws PhotoStoreException when the directory exists but cannot be removed
     */
    public static void deleteAll(String listingId) {
        deleteAll(root(), listingId);
    }

    /**
     * Same as {@link #deleteAll(String)} with the root given explicitly.
     *
     * @param root      directory that plays the role of {@link #ROOT}
     * @param listingId the listing whose photos are to go
     * @throws PhotoStoreException when the directory exists but cannot be removed
     */
    public static void deleteAll(Path root, String listingId) {
        requiredListingId(listingId);
        deleteTree(root.resolve(listingId));
    }

    /**
     * Removes photo directories that no listing claims (9.11.8).
     *
     * <p>The file system has no transaction, so a deletion that committed in the database may leave
     * its directory behind when the files could not be removed. This sweep, run at start-up, drops
     * those leftovers instead of letting them accumulate.
     *
     * @param liveListingIds every identifier that still exists; an empty collection clears the root
     * @return how many directories were removed
     * @throws PhotoStoreException when the root cannot be listed
     */
    public static int deleteOrphans(Collection<String> liveListingIds) {
        return deleteOrphans(root(), liveListingIds);
    }

    /**
     * Same as {@link #deleteOrphans(Collection)} with the root given explicitly.
     *
     * @param root           directory that plays the role of {@link #ROOT}
     * @param liveListingIds every identifier that still exists
     * @return how many directories were removed
     * @throws PhotoStoreException when the root cannot be listed
     */
    public static int deleteOrphans(Path root, Collection<String> liveListingIds) {
        if (!Files.isDirectory(root)) {
            return 0;
        }
        Collection<String> live = liveListingIds == null ? List.of() : liveListingIds;
        int removed = 0;
        try (Stream<Path> children = Files.list(root)) {
            for (Path child : children.toList()) {
                if (!Files.isDirectory(child)) {
                    continue;
                }
                if (live.contains(child.getFileName().toString())) {
                    continue;
                }
                deleteTree(child);
                removed++;
            }
        } catch (IOException notListed) {
            throw new PhotoStoreException("The photo directory could not be read.", notListed);
        }
        return removed;
    }

    /**
     * Removes a file at one position whatever its extension, so a replacement cannot leave two.
     *
     * <p>Looking at the slot rather than at a known file name is what makes replacing
     * {@code 0.png} with a jpg work: the new name is not known before the copy.
     *
     * @param directory the directory of one listing
     * @param position  the slot to clear
     * @throws IOException when the directory cannot be listed or a file cannot be removed
     */
    private static void removeAtPosition(Path directory, int position) throws IOException {
        String prefix = position + ".";
        try (Stream<Path> files = Files.list(directory)) {
            for (Path file : files.toList()) {
                if (file.getFileName().toString().startsWith(prefix)) {
                    Files.deleteIfExists(file);
                }
            }
        }
    }

    /**
     * Deletes a directory and everything under it.
     *
     * <p>Walking in reverse order removes files before the directory that holds them, which is the
     * order the file system requires. A path that does not exist is not an error.
     *
     * @param directory the directory to remove
     * @throws PhotoStoreException when something under it cannot be removed
     */
    private static void deleteTree(Path directory) {
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException notRemoved) {
            throw new PhotoStoreException("The photos could not be removed.", notRemoved);
        }
    }

    /**
     * Reads the extension of a file name in lower case, without the dot.
     *
     * @param fileName the name of the chosen file
     * @return the extension, or an empty string when the name carries none
     */
    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * Rejects an identifier that could not be a directory name of its own.
     *
     * @param listingId the identifier to check
     * @throws PhotoStoreException when it is null, too long, or carries anything but letters,
     *                             digits, dashes and underscores
     */
    private static void requiredListingId(String listingId) {
        if (listingId == null || !LISTING_ID.matcher(listingId).matches()) {
            throw new PhotoStoreException("The listing identifier cannot be used as a photo folder.");
        }
    }

    /**
     * Rejects a slot outside the six the schema allows.
     *
     * @param position the slot to check
     * @throws PhotoStoreException when it is negative or not below {@link #MAX_PHOTOS}
     */
    private static void requiredPosition(int position) {
        if (position < 0 || position >= MAX_PHOTOS) {
            throw new PhotoStoreException("A listing has photo slots 0 to " + (MAX_PHOTOS - 1) + ".");
        }
    }
}
