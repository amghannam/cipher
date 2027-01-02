package com.cipher.ui;

import com.cipher.service.FileDetails;
import java.nio.file.Path;
import java.time.Instant;

/**
 * A file or folder as the file browser shows it.
 *
 * @param details what is known about the file or folder
 */
record FolderEntry(FileDetails details) implements TableEntry {

    @Override
    public String name() {
        return details.path().getFileName().toString();
    }

    @Override
    public boolean folder() {
        return details.folder();
    }

    @Override
    public long size() {
        return details.size();
    }

    @Override
    public Instant modified() {
        return details.modified();
    }

    /**
     * Returns the location on the drive.
     *
     * @return the absolute path
     */
    Path path() {
        return details.path();
    }

    /**
     * Returns whether the operating system hides the file or folder by default.
     *
     * @return {@code true} if it is hidden
     */
    boolean hidden() {
        return details.hidden();
    }
}
