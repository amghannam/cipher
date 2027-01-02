package com.cipher.service;

import com.cipher.crypto.Passphrase;
import com.cipher.crypto.PassphrasePolicy;
import java.nio.file.Path;
import java.util.List;

/**
 * The input of an encryption operation.
 *
 * @param sources    the selected files and directories
 * @param output     the container to create
 * @param passphrase the passphrase, which the caller remains responsible for clearing
 * @param options    the choices of the user about the output
 */
public record EncryptionRequest(List<Path> sources, Path output, Passphrase passphrase, Options options) {

    /**
     * Creates a request.
     *
     * @throws IllegalArgumentException if nothing is selected or the passphrase is not acceptable
     */
    public EncryptionRequest {
        sources = List.copyOf(sources);
        output = output.toAbsolutePath().normalize();

        if (sources.isEmpty()) {
            throw new IllegalArgumentException("At least one file or directory is required");
        }

        PassphrasePolicy.problemOf(passphrase).ifPresent(problem -> {
            throw new IllegalArgumentException("The passphrase is not acceptable: " + problem);
        });
    }

    /**
     * Choices about the output.
     *
     * @param replaceExisting whether the user explicitly approved replacing an existing container
     * @param verify          whether to read the new container back before it gets its final name
     */
    public record Options(boolean replaceExisting, boolean verify) {
    }
}
