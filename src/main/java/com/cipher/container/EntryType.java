package com.cipher.container;

import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;

/**
 * The kinds of entries that a container can store.
 *
 * <p>Identifiers are part of the format and must never be reassigned. Links and special files are deliberately absent.
 */
public enum EntryType {

    /**
     * A regular file with contents.
     */
    FILE(1),

    /**
     * A directory, which has no contents of its own.
     */
    DIRECTORY(2);

    private final int identifier;

    EntryType(int identifier) {
        this.identifier = identifier;
    }

    /**
     * Returns the value that represents this type in a manifest.
     *
     * @return the format identifier
     */
    int identifier() {
        return identifier;
    }

    /**
     * Finds the type for a value read from a manifest.
     *
     * @param identifier the declared identifier
     * @return the matching type
     * @throws ContainerFormatException if the identifier is unknown
     */
    static EntryType fromIdentifier(int identifier) {
        return switch (identifier) {
            case 1 -> FILE;
            case 2 -> DIRECTORY;
            default -> throw new ContainerFormatException(ContainerProblem.MALFORMED);
        };
    }
}
