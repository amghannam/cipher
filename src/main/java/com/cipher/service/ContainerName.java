package com.cipher.service;

import com.cipher.container.ContainerEngine;
import com.cipher.container.EntryPath;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * The rules for naming container files: which names are allowed, and which name suits a selection of files.
 */
public final class ContainerName {

    private static final String NAME_FOR_MULTIPLE_ITEMS = "Encrypted files";

    private ContainerName() {
        // Prevents instantiation because the rules are stateless.
    }

    /**
     * Suggests a name without an extension for a container.
     *
     * @param sources the files and directories to encrypt
     * @return the name, or an empty string if nothing is selected
     */
    public static String suggestFor(List<Path> sources) {
        if (sources.isEmpty()) {
            return "";
        }

        Path first = sources.getFirst();
        if (sources.size() > 1 || first.getFileName() == null) {
            return NAME_FOR_MULTIPLE_ITEMS;
        }

        String filename = first.getFileName().toString();
        int extensionStart = filename.lastIndexOf('.');
        return extensionStart > 0 && !Files.isDirectory(first) ? filename.substring(0, extensionStart) : filename;
    }

    /**
     * Returns whether a name that the user entered can be used.
     *
     * @param name the name, with or without the extension of containers
     * @return {@code true} if {@link #toFilename(String)} yields a valid filename
     */
    public static boolean isValid(String name) {
        return !name.isBlank() && EntryPath.isSafeName(toFilename(name));
    }

    /**
     * Completes a name that the user entered with the extension of containers, unless it already has one.
     *
     * @param name the name
     * @return the filename
     */
    public static String toFilename(String name) {
        String stripped = name.strip();
        return hasContainerExtension(stripped) ? stripped : stripped + ContainerEngine.FILE_EXTENSION;
    }

    /**
     * Returns whether a file is a container according to its name.
     *
     * @param filename the filename
     * @return {@code true} if it has the extension of containers, in any letter case
     */
    public static boolean hasContainerExtension(String filename) {
        return filename.toLowerCase(Locale.ROOT).endsWith(ContainerEngine.FILE_EXTENSION);
    }
}
