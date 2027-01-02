package com.cipher.crypto;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertEquals;

class PassphraseStrengthEstimatorTest {

    @ParameterizedTest
    @CsvSource({
            "'', WEAK",
            "aaaaaaaaaaaaaaaaaaaa, WEAK",
            "12345678901234, WEAK",
            "Password123!, WEAK",
            "98765432109876, WEAK",
            "password password password, WEAK",
            "passwordpassword, WEAK",
            "qwertyuiop12, WEAK",
            "sunflower canyon, FAIR",
            "correct horse battery staple, GOOD",
            "copper lantern orbit velvet thunder maple, STRONG",
            "xK9$vQ2!mZ7&pL4@, STRONG"
    })
    void ratingReflectsStructure(String text, PassphraseStrength expected) {
        try (var passphrase = Passphrase.copyOf(text)) {
            assertEquals(expected, PassphraseStrengthEstimator.estimate(passphrase));
        }
    }
}
