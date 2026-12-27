package com.studenttimemanage.account.crypto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher("unit-pepper", 310_000);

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

    @Test
    void pepperMismatchDoesNotMatch() {
        String stored = hasher.hash("secret-123");
        PasswordHasher otherPepper = new PasswordHasher("another-pepper", 310_000);
        assertFalse(otherPepper.matches("secret-123", stored));
    }

    @Test
    void emptyPepperIsConsistent() {
        PasswordHasher noPepper = new PasswordHasher("", 310_000);
        String stored = noPepper.hash("secret-123");
        assertTrue(noPepper.matches("secret-123", stored));
    }
}
