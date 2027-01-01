package com.cipher.service;

import java.util.UUID;

/**
 * Creates the names of incomplete output, which users can recognize if a crash or power failure leaves it behind.
 */
final class TemporaryName {

    private static final String PREFIX = ".cipher-";
    private static final String SUFFIX = ".partial";

    private TemporaryName() {
        // Prevents instantiation because names are generated independently.
    }

    /**
     * Returns a new random name.
     *
     * @return a name of the form {@code .cipher-<random>.partial}
     */
    static String next() {
        return PREFIX + UUID.randomUUID() + SUFFIX;
    }
}
