package com.cipher.service;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Interprets text that is supposed to name a file or directory.
 */
public final class PathText {

    private PathText() {
        // Prevents instantiation because interpretation is stateless.
    }

    /**
     * Converts text to a path.
     *
     * @param text the text
     * @return the path, which may be relative or missing, or an empty result if the text cannot be a path
     */
    public static Optional<Path> parse(String text) {
        try {
            return Optional.of(Path.of(text));
        } catch (InvalidPathException _) {
            return Optional.empty();
        }
    }

    /**
     * Converts text to a directory that can currently be used.
     *
     * @param text the text, in which surrounding spaces are ignored
     * @return the directory, or an empty result unless the text is the full path of an existing directory
     */
    public static Optional<Path> existingDirectory(String text) {
        return parse(text.strip()).filter(Path::isAbsolute).filter(Files::isDirectory);
    }
}
