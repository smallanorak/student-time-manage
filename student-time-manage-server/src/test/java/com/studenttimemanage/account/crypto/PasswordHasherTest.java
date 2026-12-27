package com.studenttimemanage.account.crypto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void hashThenMatches() {
        String stored = hasher.hash("secret-123");
        assertTrue(hasher.matches("secret-123", stored));
    }

    @Test
    void wrongPasswordDoesNotMatch() {
        String stored = hasher.hash("secret-123");
        assertFalse(hasher.matches("wrong-456", stored));
    }

    @Test
    void invalidStoredHashReturnsFalse() {
        assertFalse(hasher.matches("any", "not-a-valid-hash"));
        assertFalse(hasher.matches("any", ""));
    }
}
