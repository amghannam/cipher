package com.cipher.service;

import com.cipher.crypto.Passphrase;
import java.nio.file.Path;

/**
 * The input of a decryption operation.
 *
 * @param container   the container to decrypt
 * @param destination the existing directory in which a new directory for the contents will be created
 * @param passphrase  the passphrase, which the caller remains responsible for clearing
 * @param contents    the files and directories to restore
 */
public record DecryptionRequest(
        Path container, Path destination, Passphrase passphrase, ContentSelection contents) {

    /**
     * Creates a request.
     */
    public DecryptionRequest {
        container = container.toAbsolutePath().normalize();
        destination = destination.toAbsolutePath().normalize();
    }
}
