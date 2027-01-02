package com.cipher.service;

import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The rule that an operation only writes to a directory that already exists.
 */
final class OutputDirectory {

    private OutputDirectory() {
        // Prevents instantiation because the rule is stateless.
    }

    /**
     * Requires that a directory exists.
     *
     * @param directory the directory that will contain the output
     * @throws FileProcessingException if the directory does not exist
     */
    static void requireExisting(Path directory) {
        if (!Files.isDirectory(directory)) {
            throw new FileProcessingException(FileProblem.NOT_FOUND, directory);
        }
    }
}
