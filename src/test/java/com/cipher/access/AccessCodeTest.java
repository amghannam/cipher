package com.cipher.access;

import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AccessCodeTest {

    private static final int COMBINATIONS = 10_000;

    @Test
    void onlyOneCombinationMatches() {
        for (int combination = 0; combination < COMBINATIONS; combination++) {
            var digits = String.format("%04d", combination);

            assertEquals(digits.equals("0451"), AccessCode.matches(digits), digits);
        }
    }

    @Test
    void otherLengthsDoNotMatch() {
        assertFalse(AccessCode.matches(""));
        assertFalse(AccessCode.matches("045"));
        assertFalse(AccessCode.matches("04511"));
    }
}
