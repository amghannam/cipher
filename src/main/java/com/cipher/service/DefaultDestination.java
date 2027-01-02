package com.cipher.service;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The rule for where the output of an operation is stored unless the user selects another directory.
 */
public final class DefaultDestination {

    private DefaultDestination() {
        // Prevents instantiation because the rule is stateless.
    }

    /**
     * Returns the preferred directory if it can currently be used, and otherwise the directory of the source.
     *
     * @param preferred the directory from the settings, which may be empty or refer to a disconnected drive
     * @param source    the file or directory to process
     * @return the directory, or an empty result if the source is the root of a drive and has no directory
     */
    public static Optional<Path> forSource(String preferred, Path source) {
        return existingDirectory(preferred).or(() -> Optional.ofNullable(source.toAbsolutePath().getParent()));
    }

    private static Optional<Path> existingDirectory(String directory) {
        try {
            return Optional.of(directory).filter(text -> !text.isBlank()).map(Path::of).filter(Files::isDirectory);
        } catch (InvalidPathException _) {
            return Optional.empty();
        }
    }
}
