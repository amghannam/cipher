package com.cipher.service;

import java.util.function.Predicate;

/**
 * Finds unused names by appending a number, as in {@code Report (2).pdf}.
 */
final class NumberedName {

    private static final int FIRST_SUFFIX = 2;

    private NumberedName() {
        // Prevents instantiation because the search is stateless.
    }

    /**
     * Returns the first available variation of a filename. The number is placed before the extension.
     *
     * @param filename the preferred name
     * @param isTaken  the test for names that are already in use
     * @return the preferred name if it is available, or a numbered variation
     */
    static String forFile(String filename, Predicate<String> isTaken) {
        return firstAvailable(FilenameParts.of(filename), isTaken);
    }

    /**
     * Returns the first available variation of a directory name. The number is placed at the end.
     *
     * @param directoryName the preferred name
     * @param isTaken       the test for names that are already in use
     * @return the preferred name if it is available, or a numbered variation
     */
    static String forDirectory(String directoryName, Predicate<String> isTaken) {
        return firstAvailable(new FilenameParts(directoryName, ""), isTaken);
    }

    private static String firstAvailable(FilenameParts preferred, Predicate<String> isTaken) {
        String candidate = preferred.stem() + preferred.extension();
        for (int suffix = FIRST_SUFFIX; isTaken.test(candidate); suffix++) {
            candidate = preferred.stem() + " (" + suffix + ")" + preferred.extension();
        }

        return candidate;
    }
}
