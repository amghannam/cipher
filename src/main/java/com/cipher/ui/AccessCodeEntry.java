package com.cipher.ui;

/**
 * The digits entered on the login keypad.
 *
 * <p>The access code is fixed and part of the application, so it only keeps the interface closed. Containers are
 * protected by their passphrases alone.
 */
final class AccessCodeEntry {

    private static final String ACCESS_CODE = "0451";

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
        return digits.length() == ACCESS_CODE.length();
    }

    /**
     * Returns whether the entry is the access code.
     *
     * @return {@code true} if access is granted
     */
    boolean isAccepted() {
        return ACCESS_CODE.contentEquals(digits);
    }
}
