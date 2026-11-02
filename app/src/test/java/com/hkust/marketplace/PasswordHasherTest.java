package com.hkust.marketplace;

import com.hkust.marketplace.utils.PasswordHasher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Unit tests for PasswordHasher (BR-4: passwords are stored only as a hash).
//
// What these tests pin down:
//   - the stored form is pbkdf2$iterations$salt$hash, so a format change is noticed;
//   - the salt is random, so two hashes of one password differ;
//   - verify() accepts the original password and nothing else;
//   - a record that is malformed in any way is a plain mismatch, never an exception, because the
//     three login screens call verify() without a try/catch.
//
// Running:
//   cd app
//   .\mvnw.cmd test        -> report: target/surefire-reports/
//                          -> coverage: target/site/jacoco/index.html
@DisplayName("PasswordHasher - PBKDF2 hashing and verification")
class PasswordHasherTest {

    /** A password that satisfies checkPasswordStrength: 8+ chars, upper, lower, digit. */
    private static final String PASSWORD = "CorrectHorse1";

    @Test
    @DisplayName("Two hashes of the same password differ, and both verify")
    void hash_usesAFreshSaltEveryTime() {
        // Action
        String first = PasswordHasher.hash(PASSWORD);
        String second = PasswordHasher.hash(PASSWORD);

        // Expected
        assertNotEquals(first, second, "a random salt must make two hashes of one password differ");
        assertTrue(PasswordHasher.verify(PASSWORD, first), "the first hash must verify");
        assertTrue(PasswordHasher.verify(PASSWORD, second), "the second hash must verify");
    }

    @Test
    @DisplayName("The stored value is self describing")
    void hash_writesTheDocumentedFormat() {
        // Action
        String stored = PasswordHasher.hash(PASSWORD);
        String[] parts = stored.split("\\$", -1);

        // Expected
        assertEquals(4, parts.length, "expected pbkdf2$iterations$salt$hash");
        assertEquals("pbkdf2", parts[0], "the prefix identifies the algorithm family");
        assertTrue(Integer.parseInt(parts[1]) >= 1_000,
                "the iteration count must travel with the hash and be plausible");
        assertFalse(parts[2].isEmpty(), "the salt segment must not be empty");
        assertFalse(parts[3].isEmpty(), "the hash segment must not be empty");
    }

    @Test
    @DisplayName("A stored hash accepts its own password only")
    void verify_acceptsOnlyTheOriginalPassword() {
        // Input
        String stored = PasswordHasher.hash(PASSWORD);

        // Expected
        assertTrue(PasswordHasher.verify(PASSWORD, stored), "the original password must verify");
        assertFalse(PasswordHasher.verify("correcthorse1", stored), "verification is case sensitive");
        assertFalse(PasswordHasher.verify("CorrectHorse2", stored), "a different password must not verify");
        assertFalse(PasswordHasher.verify(PASSWORD + " ", stored), "a trailing space makes a different password");
        assertFalse(PasswordHasher.verify(PASSWORD.substring(0, 7), stored), "a prefix of the password must not verify");
    }

    @Test
    @DisplayName("Hashing null or an empty password fails loudly")
    void hash_rejectsNullOrEmpty() {
        // Every caller validates the password first, so reaching hash() with nothing is a bug.
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.hash(null));
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.hash(""));
    }

    @Test
    @DisplayName("Every malformed record is a mismatch, never an exception")
    void verify_returnsFalseForMalformedRecords() {
        // Input - each of these is broken in exactly one way
        String[] malformed = {
                "pbkdf2$100000$AAAA",            // three segments instead of four
                "pbkdf2$100000$AAAA$BBBB$CCCC",  // five segments instead of four
                "bcrypt$100000$AAAA$BBBB",       // unknown prefix
                "pbkdf2$abc$AAAA$BBBB",          // iteration count is not a number
                "pbkdf2$1$AAAA$BBBB",            // iteration count below the floor
                "pbkdf2$-5$AAAA$BBBB",           // negative iteration count
                "pbkdf2$100000$****$BBBB",       // salt is not Base64
                "pbkdf2$100000$AAAA$****",       // hash is not Base64
                "pbkdf2$100000$AAAA$",           // empty hash segment
                "not-a-hash",                    // junk
                "",                              // empty record
        };

        // Action + Expected
        for (String stored : malformed) {
            assertFalse(PasswordHasher.verify(PASSWORD, stored),
                    "expected a mismatch, not an exception, for: " + stored);
        }
        assertFalse(PasswordHasher.verify(PASSWORD, null), "a null record must not verify");
        assertFalse(PasswordHasher.verify(null, PasswordHasher.hash(PASSWORD)), "a null password must not verify");
        assertFalse(PasswordHasher.verify("", PasswordHasher.hash(PASSWORD)), "an empty password must not verify");
    }

    @Test
    @DisplayName("isHashed recognises the stored form and only that")
    void isHashed_recognisesOnlyTheStoredForm() {
        // Input
        String stored = PasswordHasher.hash(PASSWORD);

        // Expected
        assertTrue(PasswordHasher.isHashed(stored), "a value produced by hash() must be recognised");
        assertFalse(PasswordHasher.isHashed(PASSWORD), "a raw password must not be recognised");
        assertFalse(PasswordHasher.isHashed("pbkdf2$100000$AAAA"), "the segment count must match");
        assertFalse(PasswordHasher.isHashed("bcrypt$100000$AAAA$BBBB"), "the prefix must match");
        assertFalse(PasswordHasher.isHashed(""), "an empty value must not be recognised");
        assertFalse(PasswordHasher.isHashed(null), "null must not be recognised");
    }

    @Test
    @DisplayName("The stored value never contains the password")
    void hash_doesNotLeakThePassword() {
        // Action
        String stored = PasswordHasher.hash(PASSWORD);

        // Expected
        assertNotEquals(PASSWORD, stored, "the password itself must not be stored");
        assertFalse(stored.contains(PASSWORD), "the password must not appear anywhere in the stored value");
    }
}
