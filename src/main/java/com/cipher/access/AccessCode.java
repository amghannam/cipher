package com.cipher.access;

/**
 * The code that opens the application.
 *
 * <p>The code is fixed and part of the application, so it only keeps the interface closed. Containers are protected by
 * their passphrases alone.
 */
public final class AccessCode {

    private static final String CODE = "0451";

    /**
     * The number of digits in the code.
     */
    public static final int LENGTH = CODE.length();

    private AccessCode() {
        // Prevents instantiation because the code is fixed.
    }

    /**
     * Returns whether digits are the access code.
     *
     * @param digits the entered digits
     * @return {@code true} if access is granted
     */
    public static boolean matches(CharSequence digits) {
        return CODE.contentEquals(digits);
    }
}
