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
     * <p>An item that is named like a container itself gets a numbered name, because the new container would otherwise
     * have to replace it.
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

        var filename = first.getFileName().toString();
        if (hasContainerExtension(filename)) {
            return FilenameParts.of(NumberedName.forFile(filename, filename::equals)).stem();
        }

        return Files.isDirectory(first) ? filename : FilenameParts.of(filename).stem();
    }

    /**
     * Returns whether a name that the user entered can be used.
     *
     * @param name the name, with or without the extension of containers
     * @return {@code true} if {@link #toFilename(String)} yields a valid filename
     */
    public static boolean isValid(String name) {
        var filename = toFilename(name);
        return !filename.equalsIgnoreCase(ContainerEngine.FILE_EXTENSION) && EntryPath.isSafeName(filename);
    }

    /**
     * Returns whether a name that the user entered exceeds the length that filesystems support.
     *
     * @param name the name, with or without the extension of containers
     * @return {@code true} if it has to be shortened
     */
    public static boolean isTooLong(String name) {
        return toFilename(name).length() > EntryPath.MAXIMUM_NAME_LENGTH;
    }

    /**
     * Completes a name that the user entered with the extension of containers, unless it already has one.
     *
     * @param name the name
     * @return the filename
     */
    public static String toFilename(String name) {
        var stripped = name.strip();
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
