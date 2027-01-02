package com.cipher.service;

import java.nio.file.Path;

/**
 * A file or directory that is waiting to be encrypted.
 *
 * @param path      the absolute, normalized location
 * @param directory whether the item is a directory
 */
public record QueueItem(Path path, boolean directory) {

    /**
     * Returns the name to present to users.
     *
     * @return the last element of the path, or the whole path for a drive root
     */
    public String name() {
        return PathText.nameOf(path);
    }

    /**
     * Returns whether this item is already a container according to its name.
     *
     * @return {@code true} if it is a file with the extension of containers
     */
    public boolean isContainer() {
        return !directory && ContainerName.hasContainerExtension(name());
    }
}
