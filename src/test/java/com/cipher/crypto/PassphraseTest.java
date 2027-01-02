package com.cipher.crypto;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PassphraseTest {

    @Test
    void composedAndDecomposedCharactersMatch() {
        try (var composed = Passphrase.copyOf("caf\u00E9");
             var decomposed = Passphrase.copyOf("cafe\u0301")) {

            assertTrue(composed.matches(decomposed));
        }
    }

    @Test
    void comparisonIsCaseSensitive() {
        try (var lower = Passphrase.copyOf("secret"); var upper = Passphrase.copyOf("Secret")) {
            assertFalse(lower.matches(upper));
        }
    }

    @Test
    void lengthCountsCodePoints() {
        try (var passphrase = Passphrase.copyOf("ab\uD83D\uDD12")) {
            assertEquals(3, passphrase.length());
        }
    }

    @ParameterizedTest
    @CsvSource({"' secret', true", "'secret ', true", "'secret ', true", "' ', true", "'two words', false",
            "'', false"})
    void surroundingSpaceIsRecognized(String text, boolean expected) {
        try (var passphrase = Passphrase.copyOf(text)) {
            assertEquals(expected, passphrase.hasSurroundingSpace());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"a\u200Bb", "\uFEFFab", "a\u200Fb", "a\u00ADb", "a\u00A0b", "a\u3000b", "a\u2028b",
            "a\u0085b", "a\uD83Db"})
    void invisibleCharactersAreRecognized(String text) {
        try (var passphrase = Passphrase.copyOf(text)) {
            assertTrue(passphrase.hasInvisibleCharacter());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "two words ", "~!@#$%^&*()_+{}|:\"<>?", "\u00FC\u0436\u0639\u4E2D", "\uD83D\uDE00",
            "\uD83D\uDC69\u200D\uD83D\uDCBB", "\u0645\u06CC\u200C\u062E\u0648\u0627\u0647\u0645"})
    void visibleCharactersOfAllLanguagesAreOrdinary(String text) {
        try (var passphrase = Passphrase.copyOf(text)) {
            assertFalse(passphrase.hasInvisibleCharacter());
        }
    }

    @Test
    void closingOverwritesCharactersAndPreventsUse() {
        var passphrase = Passphrase.copyOf("secret");
        char[] buffer = passphrase.characters();

        passphrase.close();

        assertArrayEquals(new char[buffer.length], buffer);
        assertThrows(IllegalStateException.class, passphrase::characters);
    }
}
