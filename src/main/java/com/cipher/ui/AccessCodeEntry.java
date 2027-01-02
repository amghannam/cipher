package com.cipher.ui;

import com.cipher.access.AccessCode;

/**
 * The digits entered on the login keypad, which has room for as many as the access code contains.
 */
final class AccessCodeEntry {

    private final StringBuilder digits = new StringBuilder();

    /**
     * Adds a digit unless the entry is already complete.
     *
     * @param digit a value from 0 to 9
     */
    void append(int digit) {
        if (!isComplete()) {
            digits.append(digit);
        }
    }

    /**
     * Removes the last digit, if there is one.
     */
    void removeLast() {
        digits.setLength(Math.max(0, digits.length() - 1));
    }

    /**
     * Removes all digits.
     */
    void clear() {
        digits.setLength(0);
    }

    /**
     * Returns the number of entered digits.
     *
     * @return the number of digits
     */
    int length() {
        return digits.length();
    }

    /**
     * Returns whether enough digits were entered to check them.
     *
     * @return {@code true} if the entry is as long as the access code
     */
    boolean isComplete() {
        return digits.length() == AccessCode.LENGTH;
    }

    /**
     * Returns the entered digits.
     *
     * @return the digits in the order in which they were entered
     */
    String digits() {
        return digits.toString();
    }
}
