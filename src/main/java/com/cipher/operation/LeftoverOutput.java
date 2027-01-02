package com.cipher.operation;

import com.cipher.exception.LeftoverContents;
import com.cipher.exception.LeftoverOutputException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;

/**
 * Temporary output that an operation could not delete, so that the user has to do it.
 *
 * @param path     the file or folder, for display only
 * @param contents what the output can contain
 */
public record LeftoverOutput(Path path, LeftoverContents contents) {

    /**
     * Finds out whether an operation left output behind.
     *
     * @param failure the failure or cancellation that ended the operation
     * @return the remaining output, or an empty result if the cleanup succeeded
     */
    public static Optional<LeftoverOutput> of(Throwable failure) {
        return Arrays.stream(failure.getSuppressed())
                .filter(LeftoverOutputException.class::isInstance)
                .map(LeftoverOutputException.class::cast)
                .map(leftover -> new LeftoverOutput(leftover.path(), leftover.contents()))
                .findFirst();
    }

    /**
     * Explains what remains, why it matters, and what the user should do.
     *
     * @return the explanation, which the path has to follow
     */
    public String explanation() {
        return switch (contents) {
            case ENCRYPTED -> "A temporary file could not be deleted, probably because another program is using it. "
                    + "It contains only encrypted data. Delete it yourself:";
            case DECRYPTED -> "Temporary files could not be deleted, probably because another program is using them. "
                    + "They can contain your decrypted files. Delete this folder yourself:";
        };
    }
}
