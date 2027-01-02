package com.cipher.crypto;

import java.util.Optional;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;

class PassphrasePolicyTest {

    @ParameterizedTest
    @ValueSource(strings = {"aaaaaaaaaaaa", "            ", "aaaaaaaaaaab", "abababababab", "abcabcabcabc",
            "123456789012", "987654321098", "112233445566", "abcdefghijkl", "qwertyuiop12", "1q2w3e4r5t6y",
            "!@#$%^&*()12", "password1234", "Password123!", "P@ssw0rd1234", "hello hello hello", "iloveyou2024",
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00"
                    + "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00"})
    void patternsAreRejected(String text) {
        assertEquals(Optional.of(PassphraseProblem.PREDICTABLE), problemOf(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sunny garden", "kitchen12345", "my secret password", "483920175628", "to be or not to be",
            "dragon eats monkey", "correct horse battery staple",
            "\u65E5\u672C\u8A9E\u306E\u30D1\u30B9\u30D5\u30EC\u30FC\u30BA\u3067\u3059"})
    void weakButIndividualPassphrasesAreAccepted(String text) {
        assertEquals(Optional.empty(), problemOf(text));
    }

    @Test
    void lengthLimitsAreInclusive() {
        var longest = "correct horse battery staple ".repeat(PassphrasePolicy.MAXIMUM_LENGTH)
                .substring(0, PassphrasePolicy.MAXIMUM_LENGTH);

        assertEquals(Optional.of(PassphraseProblem.TOO_SHORT), problemOf("sunny garde"));
        assertEquals(Optional.empty(), problemOf("sunny garden"));
        assertEquals(Optional.empty(), problemOf(longest));
        assertEquals(Optional.of(PassphraseProblem.TOO_LONG), problemOf(longest + "x"));
    }

    @RepeatedTest(100)
    void generatedPassphrasesAreAccepted() {
        assertEquals(Optional.empty(), problemOf(new PassphraseGenerator().generate()));
    }

    private static Optional<PassphraseProblem> problemOf(String text) {
        try (var passphrase = Passphrase.copyOf(text)) {
            return PassphrasePolicy.problemOf(passphrase);
        }
    }
}
