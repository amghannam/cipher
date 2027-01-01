package com.cipher.service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;

/**
 * Classifies filesystem objects by how CIPHER treats them.
 *
 * <p>Windows marks junctions and cloud-synchronized files with the same kind of reparse point. Junctions lead to
 * another location, while cloud files are ordinary files that merely need special storage, so the two are told apart by
 * whether the object resolves to its own location.
 */
enum FileKind {

    /**
     * A regular file, including one managed by a cloud synchronization client.
     */
    FILE,

    /**
     * A directory that is not a junction.
     */
    DIRECTORY,

    /**
     * A symbolic link, a junction, or a device, none of which is ever followed or stored.
     */
    UNSUPPORTED;

    private static final boolean IS_WINDOWS = File.separatorChar == '\\';

    /**
     * Classifies a filesystem object without following it if it is a link.
     *
     * @param path       the object
     * @param attributes the attributes of the object itself
     * @return the kind of the object
     */
    static FileKind of(Path path, BasicFileAttributes attributes) {
        if (attributes.isSymbolicLink() || (attributes.isOther() && !isInPlaceReparsePoint(path))) {
            return UNSUPPORTED;
        }

        return attributes.isDirectory() ? DIRECTORY : FILE;
    }

    /**
     * Reads the attributes of a filesystem object without following links.
     *
     * @param path the object
     * @return the attributes of the object itself
     * @throws IOException if the attributes cannot be read
     */
    static BasicFileAttributes readAttributes(Path path) throws IOException {
        return Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    }

    private static boolean isInPlaceReparsePoint(Path path) {
        Path absolute = path.toAbsolutePath().normalize();

        if (!IS_WINDOWS || absolute.getParent() == null) {
            return false;
        }

        try {
            Path ownLocation = absolute.getParent().toRealPath().resolve(absolute.getFileName());
            return absolute.toRealPath().equals(ownLocation);
        } catch (IOException _) {
            return false; // An object that cannot be resolved is treated like a link and reported as skipped.
        }
    }
}
