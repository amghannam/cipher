package com.cipher.ui;

import java.time.Instant;

/**
 * A file or folder in an {@link EntryTable}, whether it is on a drive or inside a container.
 */
interface TableEntry {

    /**
     * Returns the text that identifies the entry.
     *
     * @return the name
     */
    String name();

    /**
     * Returns whether the entry can contain other entries.
     *
     * @return {@code true} for folders
     */
    boolean folder();

    /**
     * Returns the size of a file.
     *
     * @return the number of bytes, or zero for a folder
     */
    long size();

    /**
     * Returns the time of the last change.
     *
     * @return the modification time
     */
    Instant modified();
}
