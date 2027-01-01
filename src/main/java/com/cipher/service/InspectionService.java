package com.cipher.service;

import com.cipher.container.ContainerEngine;
import com.cipher.container.ContainerReader;
import com.cipher.container.Manifest;
import com.cipher.crypto.Passphrase;
import com.cipher.exception.CipherException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.OperationMonitor;
import com.cipher.operation.OperationPhase;
import com.cipher.service.ContentCopier.Endpoint;

import java.io.OutputStream;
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
        try (ContainerFile container = ContainerFile.open(engine, path)) {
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
        try (ContainerFile container = ContainerFile.open(engine, path)) {
            monitor.enterPhase(OperationPhase.DERIVING_KEY);
            ContainerReader reader = container.unlock(passphrase);
            Manifest manifest = reader.manifest();

            monitor.startProcessing(manifest.totalSize());
            Endpoint<OutputStream> discarded = new Endpoint<>(OutputStream.nullOutputStream(), path);
            ContentCopier copier = new ContentCopier(monitor);
            if (!copier.copy(new Endpoint<>(reader.contents(), path), discarded, manifest.totalSize())) {
                throw new ContainerFormatException(ContainerProblem.TRUNCATED);
            }

            container.verifyEnd(reader);
            return new VerificationResult(manifest.entries().size(), manifest.totalSize());
        }
    }
}
