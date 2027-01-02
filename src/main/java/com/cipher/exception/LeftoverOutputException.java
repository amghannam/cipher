package com.cipher.exception;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Signals that the temporary output of an operation could not be deleted.
 *
 * <p>Operations never throw this exception themselves. It is a suppressed exception of the failure or cancellation
 * that made the cleanup necessary. The path is meant for display and must not be written to persistent logs.
 */
public final class LeftoverOutputException extends CipherException {

    private final transient Path path;
    private final LeftoverContents contents;

    /**
     * Creates an exception for output that remains.
     *
     * @param path     the temporary file or directory
     * @param contents what the output can contain
     * @param failure  the failure reported by the filesystem
     */
    public LeftoverOutputException(Path path, LeftoverContents contents, IOException failure) {
        super("Temporary output could not be deleted.", failure);
        this.path = Objects.requireNonNull(path);
        this.contents = Objects.requireNonNull(contents);
    }

    /**
     * Returns the temporary file or directory, for display only.
     *
     * @return the path
     */
    public Path path() {
        return path;
    }

    /**
     * Returns what the output can contain.
     *
     * @return the contents
     */
    public LeftoverContents contents() {
        return contents;
    }
}
