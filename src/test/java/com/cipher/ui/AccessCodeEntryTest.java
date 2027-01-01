package com.cipher.ui;

import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccessCodeEntryTest {

    private static final int COMBINATIONS = 10_000;

    private final AccessCodeEntry entry = new AccessCodeEntry();

    @Test
    void onlyOneCombinationIsAccepted() {
        for (int combination = 0; combination < COMBINATIONS; combination++) {
            String digits = String.format("%04d", combination);

            entry.clear();
            enter(digits);

            assertEquals(digits.equals("0451"), entry.isAccepted(), digits);
        }
    }

    @Test
    void incompleteEntryIsNotAccepted() {
        enter("045");

        assertFalse(entry.isComplete());
        assertFalse(entry.isAccepted());
    }

    @Test
    void digitsBeyondCompleteEntryAreIgnored() {
        enter("04519");

        assertTrue(entry.isAccepted());
    }

    @Test
    void lastDigitCanBeCorrected() {
        entry.removeLast();
        enter("0452");
        entry.removeLast();
        enter("1");

        assertTrue(entry.isAccepted());
    }

    private void enter(String digits) {
        digits.chars().forEach(digit -> entry.append(Character.digit(digit, 10)));
    }
}
