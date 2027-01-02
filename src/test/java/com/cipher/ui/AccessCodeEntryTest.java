package com.cipher.ui;

import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccessCodeEntryTest {

    private final AccessCodeEntry entry = new AccessCodeEntry();

    @Test
    void fourDigitsCompleteEntry() {
        enter("123");
        assertFalse(entry.isComplete());

        enter("4");

        assertTrue(entry.isComplete());
        assertEquals("1234", entry.digits());
    }

    @Test
    void clearedEntryIsEmpty() {
        enter("12");

        entry.clear();

        assertEquals(0, entry.length());
    }

    @Test
    void digitsBeyondCompleteEntryAreIgnored() {
        enter("12345");

        assertEquals("1234", entry.digits());
    }

    @Test
    void lastDigitCanBeCorrected() {
        entry.removeLast();
        enter("1235");
        entry.removeLast();
        enter("4");

        assertEquals("1234", entry.digits());
    }

    private void enter(String digits) {
        digits.chars().forEach(digit -> entry.append(Character.digit(digit, 10)));
    }
}
