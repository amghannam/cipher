package com.cipher.ui;

import com.cipher.container.EntryPath;
import com.cipher.container.ManifestEntry;
import java.time.Instant;

/**
 * A file or folder inside a container. Its name includes the folders that lead to it.
 *
 * @param entry the entry of the container
 */
record ContentEntry(ManifestEntry entry) implements TableEntry {

    @Override
    public String name() {
        return entry.path().toString();
    }

    @Override
    public boolean folder() {
        return !entry.isFile();
    }

    @Override
    public long size() {
        return entry.size();
    }

    @Override
    public Instant modified() {
        return Instant.ofEpochMilli(entry.lastModifiedMillis());
    }

    /**
     * Returns the location inside the container.
     *
     * @return the path
     */
    EntryPath path() {
        return entry.path();
    }
}
