package com.hkust.marketplace.utils;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * Hashes and verifies account passwords. Passwords are never stored in plaintext (BR-4).
 *
 * <p>{@link com.hkust.marketplace.models.User} calls {@link #hash(String)} in its constructor, so
 * every account -- seeded or registered -- holds a hash, and the three login screens call
 * {@link #verify(String, String)} instead of comparing strings.
 *
 * <p>A stored password is one self-describing string:
 *
 * <pre>pbkdf2$&lt;iterations&gt;$&lt;Base64(salt)&gt;$&lt;Base64(hash)&gt;</pre>
 *
 * <p>It is derived with {@code PBKDF2WithHmacSHA256}, which ships with the JDK, so the project
 * needs no third-party dependency. The {@code pbkdf2} prefix makes a future algorithm change
 * detectable, and the iteration count travels with the record so that hashes created with an
 * older default keep verifying after the default is raised.
 *
 * <p>The class is stateless, therefore thread safe, and is not meant to be instantiated.
 */
public final class PasswordHasher {

    /** Key derivation function used for every stored password. */
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";

    /** First segment of a stored password; identifies the algorithm family. */
    private static final String PREFIX = "pbkdf2";

    /** Segment separator inside a stored password. */
    private static final char SEPARATOR = '$';

    /** Iterations used for newly created hashes. */
    private static final int DEFAULT_ITERATIONS = 100_000;

    /** Length of the random salt in bytes. */
    private static final int SALT_BYTES = 16;

    /** Length of the derived key in bits. */
    private static final int KEY_LENGTH_BITS = 256;

    /** Number of segments a well formed stored password has. */
    private static final int SEGMENTS = 4;

    /**
     * Lowest iteration count accepted from a stored password. Anything below this is treated as a
     * corrupted record rather than a weak hash, so a tampered value cannot turn verification into
     * a single round of hashing.
     */
    private static final int MIN_ITERATIONS = 1_000;

    /** Cryptographically strong source of salts; {@link SecureRandom} is thread safe. */
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
        // Utility class: no instances.
    }

    /**
     * Hashes a raw password with a fresh random salt.
     *
     * <p>Two calls with the same password deliberately produce different results, because each
     * call generates its own salt. Nothing about the password is logged or returned in an error.
     *
     * @param rawPassword the password exactly as the user typed it
     * @return the stored form {@code pbkdf2$iterations$Base64(salt)$Base64(hash)}
     * @throws IllegalArgumentException if {@code rawPassword} is null or empty; every caller
     *                                  validates the password before it gets here, so this only
     *                                  fires on a programming error
     */
    public static String hash(String rawPassword) {
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw new IllegalArgumentException("The password to hash must not be null or empty.");
        }
        byte[] salt = randomSalt();
        byte[] derived = deriveKey(rawPassword, salt, DEFAULT_ITERATIONS, KEY_LENGTH_BITS);
        return PREFIX + SEPARATOR + DEFAULT_ITERATIONS + SEPARATOR
                + encode(salt) + SEPARATOR + encode(derived);
    }

    /**
     * Checks a raw password against a stored one.
     *
     * <p>Every unusable input -- a null or empty password, a null or empty record, a record whose
     * prefix or segment count is wrong, an iteration count that cannot be parsed, a Base64 segment
     * that cannot be decoded -- returns {@code false} instead of throwing. Callers on the login
     * screens therefore need no {@code try}/{@code catch}.
     *
     * <p>The comparison uses {@link MessageDigest#isEqual(byte[], byte[])} so that it does not
     * leak, through timing, how many leading bytes matched.
     *
     * @param rawPassword the password exactly as the user typed it
     * @param stored      a value previously produced by {@link #hash(String)}
     * @return {@code true} only if the password reproduces the stored hash
     */
    public static boolean verify(String rawPassword, String stored) {
        if (rawPassword == null || rawPassword.isEmpty() || stored == null || stored.isEmpty()) {
            return false;
        }
        String[] parts = split(stored);
        if (parts.length != SEGMENTS || !PREFIX.equals(parts[0])) {
            return false;
        }
        int iterations = parseIterations(parts[1]);
        if (iterations < 0) {
            return false;
        }
        byte[] salt = decode(parts[2]);
        byte[] expected = decode(parts[3]);
        if (salt == null || expected == null || expected.length == 0) {
            return false;
        }
        byte[] actual = deriveKey(rawPassword, salt, iterations, expected.length * Byte.SIZE);
        return MessageDigest.isEqual(expected, actual);
    }

    /**
     * Tells whether a value already looks like a stored password.
     *
     * <p>Only the prefix and the segment count are inspected, so this is cheap and cannot fail.
     * It exists so that callers which receive a password from somewhere other than a text field --
     * an administrator resetting another account, a migration, a test fixture -- can avoid hashing
     * a hash.
     *
     * @param value the value to inspect, may be null
     * @return {@code true} if the value carries the expected prefix and segment count
     */
    public static boolean isHashed(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        String[] parts = split(value);
        return parts.length == SEGMENTS && PREFIX.equals(parts[0]);
    }

    // ---------------------------------------------------------------------------------------------
    // Internals
    // ---------------------------------------------------------------------------------------------

    /** Splits a stored value on {@link #SEPARATOR}, keeping empty segments so counts stay exact. */
    private static String[] split(String value) {
        return value.split(Pattern.quote(String.valueOf(SEPARATOR)), -1);
    }

    /** Returns {@link #SALT_BYTES} random bytes from a cryptographically strong source. */
    private static byte[] randomSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return salt;
    }

    /**
     * Runs the key derivation function.
     *
     * <p>A failure here means the JVM cannot perform PBKDF2 at all, which is an environment fault
     * and not a wrong password, so it is reported as an unchecked exception rather than a
     * {@code false} result. The password itself is never included in the message.
     */
    private static byte[] deriveKey(String rawPassword, byte[] salt, int iterations, int keyLengthBits) {
        char[] characters = rawPassword.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(characters, salt, iterations, keyLengthBits);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Cannot derive a password hash with " + ALGORITHM + ".", e);
        } finally {
            spec.clearPassword();
            Arrays.fill(characters, '\0');
        }
    }

    private static String encode(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    /** Returns null instead of throwing, so {@link #verify(String, String)} stays branch-only. */
    private static byte[] decode(String text) {
        try {
            return Base64.getDecoder().decode(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Returns the iteration count, or -1 if it is malformed or implausibly small. */
    private static int parseIterations(String text) {
        try {
            int iterations = Integer.parseInt(text);
            return iterations >= MIN_ITERATIONS ? iterations : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
