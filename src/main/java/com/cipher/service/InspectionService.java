package com.cipher.service;

import com.cipher.container.ContainerEngine;
import com.cipher.container.Manifest;
import com.cipher.crypto.Passphrase;
import com.cipher.exception.CipherException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.CancellationToken;
import com.cipher.operation.OperationMonitor;
import com.cipher.operation.OperationPhase;
import java.nio.file.Path;

/**
 * Examines containers without restoring their contents.
 */
public final class InspectionService {

    private final ContainerEngine engine;

    /**
     * Creates the service.
     *
     * @param engine the container engine
     */
    public InspectionService(ContainerEngine engine) {
        this.engine = engine;
    }

    /**
     * Reads the public information of a container and validates its structure. No passphrase is involved.
     *
     * @param path the container
     * @return the public information, which also describes structural problems
     * @throws FileProcessingException if the file cannot be read
     */
    public ContainerInspection inspect(Path path) {
        try (var container = ContainerFile.open(engine, path)) {
            try {
                return new ContainerInspection(path, container.length(), container.readHeader(), null);
            } catch (ContainerFormatException e) {
                return new ContainerInspection(path, container.length(), null, e.problem());
            }
        }
    }

    /**
     * Authenticates the complete contents of a container. Decrypted data is discarded and never written to disk.
     *
     * @param path       the container
     * @param passphrase the passphrase, which the caller remains responsible for clearing
     * @param monitor    the receiver of progress and source of cancellation requests
     * @return the result, which exists only if every byte authenticated
     * @throws CipherException if the container is not authentic, or the operation fails or is cancelled
     */
    public VerificationResult verify(Path path, Passphrase passphrase, OperationMonitor monitor) {
        try (var container = ContainerFile.open(engine, path)) {
            return new VerificationResult(container.authenticate(passphrase, monitor, OperationPhase.PROCESSING));
        }
    }

    /**
     * Reads what a container holds. Names and sizes are authentic, but the files themselves are not examined.
     *
     * @param path       the container
     * @param passphrase the passphrase, which the caller remains responsible for clearing
     * @return the contents
     * @throws CipherException if the passphrase is wrong, the list is not authentic, or the file cannot be read
     */
    public Manifest listContents(Path path, Passphrase passphrase) {
        var monitor = new OperationMonitor(new CancellationToken(), _ -> {
        });
        try (var container = ContainerFile.open(engine, path)) {
            return container.unlock(passphrase, monitor).manifest();
        }
    }
}
