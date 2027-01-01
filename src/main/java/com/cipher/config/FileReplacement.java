package com.cipher.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Writes small files so that a failure leaves the previous contents intact.
 */
final class FileReplacement {

    private static final String TEMPORARY_SUFFIX = ".tmp";

    private FileReplacement() {
        // Prevents instantiation because writing is stateless.
    }

    /**
     * Creates or replaces a file, and creates its directory if necessary.
     *
     * @param file     the file
     * @param contents the new contents
     * @throws IOException if the file cannot be written
     */
    static void write(Path file, String contents) throws IOException {
        Path temporary = file.resolveSibling(file.getFileName() + TEMPORARY_SUFFIX);
        Files.createDirectories(file.getParent());
        Files.writeString(temporary, contents);
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
