package com.cipher.service;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Converts between paths and the text that users enter or see.
 */
public final class PathText {

    private static final Pattern QUOTATION = Pattern.compile("^\"(.*)\"$"); // Windows copies paths like this.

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
     * Returns the name of a file or directory to present to users.
     *
     * @param path the path
     * @return the last element of the path, or the whole path for the root of a drive
     */
    public static String nameOf(Path path) {
        return path.getFileName() == null ? path.toString() : path.getFileName().toString();
    }

    /**
     * Converts text to a full path.
     *
     * @param text the text, in which surrounding spaces and quotation marks are ignored
     * @return the path, which may be missing, or an empty result if the text is not an absolute path
     */
    public static Optional<Path> fullPath(String text) {
        return parse(QUOTATION.matcher(text.strip()).replaceFirst("$1")).filter(Path::isAbsolute);
    }

    /**
     * Converts text to a directory that can currently be used. This can take seconds if a network does not respond.
     *
     * @param text the text, in which surrounding spaces and quotation marks are ignored
     * @return the directory, or an empty result unless the text is the full path of an existing directory
     */
    public static Optional<Path> existingDirectory(String text) {
        return fullPath(text).filter(Files::isDirectory);
    }
}
