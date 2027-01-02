package com.cipher.service;

import com.cipher.exception.LeftoverContents;
import com.cipher.exception.LeftoverOutputException;
import java.io.IOException;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Removes the output of operations that did not complete.
 */
final class TemporaryOutput {

    private static final Logger LOGGER = LoggerFactory.getLogger(TemporaryOutput.class);

    private TemporaryOutput() {
        // Prevents instantiation because removal is stateless.
    }

    /**
     * Deletes temporary output.
     *
     * @param location the temporary file or directory
     * @param contents what the output can contain
     * @throws LeftoverOutputException if something remains because other programs keep using it
     */
    static void discard(Path location, LeftoverContents contents) {
        try {
            TolerantFiles.delete(location);
        } catch (IOException e) {
            LOGGER.warn("Temporary output could not be deleted ({})", e.getClass().getSimpleName());
            throw new LeftoverOutputException(location, contents, e);
        }
    }
}
