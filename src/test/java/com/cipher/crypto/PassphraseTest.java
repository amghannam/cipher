package com.cipher.crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PassphraseTest {

    @Test
    void composedAndDecomposedCharactersMatch() {
        try (Passphrase composed = Passphrase.copyOf("caf\u00E9");
                Passphrase decomposed = Passphrase.copyOf("cafe\u0301")) {

            assertTrue(composed.matches(decomposed));
        }
    }

    @Test
    void comparisonIsCaseSensitive() {
        try (Passphrase lower = Passphrase.copyOf("secret"); Passphrase upper = Passphrase.copyOf("Secret")) {
            assertFalse(lower.matches(upper));
        }
    }

    @Test
    void lengthCountsCodePoints() {
        try (Passphrase passphrase = Passphrase.copyOf("ab\uD83D\uDD12")) {
            assertEquals(3, passphrase.length());
        }
    }

    @Test
    void minimumLengthIsInclusive() {
        try (Passphrase tooShort = Passphrase.copyOf("a".repeat(Passphrase.MINIMUM_LENGTH - 1));
                Passphrase longEnough = Passphrase.copyOf("a".repeat(Passphrase.MINIMUM_LENGTH))) {

            assertFalse(tooShort.meetsMinimumLength());
            assertTrue(longEnough.meetsMinimumLength());
        }
    }

    @Test
    void closingOverwritesCharactersAndPreventsUse() {
        Passphrase passphrase = Passphrase.copyOf("secret");
        char[] buffer = passphrase.characters();

        passphrase.close();

        assertArrayEquals(new char[buffer.length], buffer);
        assertThrows(IllegalStateException.class, passphrase::characters);
    }
}
