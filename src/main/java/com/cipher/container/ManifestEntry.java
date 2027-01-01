package com.cipher.container;

import java.util.Objects;

/**
 * The private metadata of one stored file or directory.
 *
 * @param type               the kind of entry
 * @param path               the location of the entry inside the container
 * @param size               the length of the contents in bytes, which is zero for directories
 * @param lastModifiedMillis the modification time in milliseconds since the Unix epoch
 */
public record ManifestEntry(EntryType type, EntryPath path, long size, long lastModifiedMillis) {

    /**
     * Creates an entry.
     *
     * @throws IllegalArgumentException if the size is negative, or is not zero for a directory
     */
    public ManifestEntry {
        Objects.requireNonNull(type);
        Objects.requireNonNull(path);

        if (size < 0 || (type == EntryType.DIRECTORY && size != 0)) {
            throw new IllegalArgumentException("The entry has an invalid size");
        }
    }

    /**
     * Returns whether this entry has contents in the payload.
     *
     * @return {@code true} for files, including empty ones
     */
    public boolean isFile() {
        return type == EntryType.FILE;
    }
}
