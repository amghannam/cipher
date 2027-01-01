package com.cipher.service;

import java.io.IOException;
import java.nio.file.CopyOption;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

/**
 * Renames finished output, tolerating brief interference from other programs.
 *
 * <p>On Windows, virus scanners and search indexers open new files for a moment, during which the files and the
 * directories that contain them cannot be renamed.
 */
final class OutputMove {

    private static final int MAXIMUM_ATTEMPTS = 20;
    private static final Duration RETRY_DELAY = Duration.ofMillis(100);

    private OutputMove() {
        // Prevents instantiation because moving is stateless.
    }

    /**
     * Renames a file or directory within its volume.
     *
     * @param source  the current location
     * @param target  the final location
     * @param options the move options
     * @throws FileAlreadyExistsException if the target exists and the options do not allow replacing it
     * @throws IOException                if the move keeps failing
     */
    static void move(Path source, Path target, CopyOption... options) throws IOException {
        for (int attempt = 1; true; attempt++) {
            try {
                Files.move(source, target, options);
                return;
            } catch (FileAlreadyExistsException e) {
                throw e;
            } catch (FileSystemException e) {
                if (attempt == MAXIMUM_ATTEMPTS || !pause()) {
                    throw e;
                }
            }
        }
    }

    private static boolean pause() {
        try {
            Thread.sleep(RETRY_DELAY);
            return true;
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
