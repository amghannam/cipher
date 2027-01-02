package com.cipher.service;

import com.cipher.container.ContainerEngine;
import com.cipher.container.ContainerHeader;
import com.cipher.container.ContainerReader;
import com.cipher.container.EncryptedPayload;
import com.cipher.container.Manifest;
import com.cipher.crypto.Passphrase;
import com.cipher.exception.CipherException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.OperationMonitor;
import com.cipher.operation.OperationPhase;
import com.cipher.service.ContentCopier.Endpoint;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A container on disk that is open for reading.
 */
final class ContainerFile implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(ContainerFile.class);

    private final ContainerEngine engine;
    private final Path path;
    private final FileChannel channel;
    private final InputStream input;
    private final long length;

    private ContainerFile(ContainerEngine engine, Path path) throws IOException {
        this.engine = engine;
        this.path = path;
        this.channel = FileChannel.open(path, StandardOpenOption.READ);
        this.input = new BufferedInputStream(Channels.newInputStream(channel));
        this.length = channel.size();
    }

    @Override
    public void close() {
        try {
            channel.close();
        } catch (IOException e) {
            LOGGER.debug("A container could not be closed ({})", e.getClass().getSimpleName());
        }
    }

    /**
     * Opens a container file without examining its contents.
     *
     * @param engine the container engine
     * @param path   the container
     * @return the open file
     * @throws FileProcessingException  if the file cannot be opened
     * @throws ContainerFormatException if the path refers to a directory
     */
    static ContainerFile open(ContainerEngine engine, Path path) {
        if (Files.isDirectory(path)) {
            throw new ContainerFormatException(ContainerProblem.NOT_A_CONTAINER);
        }

        return access(path, () -> new ContainerFile(engine, path));
    }

    /**
     * Returns the size of the container.
     *
     * @return the length in bytes
     */
    long length() {
        return length;
    }

    /**
     * Reads and validates the public header.
     *
     * @return the header
     * @throws ContainerFormatException if the structure is invalid or unsupported
     * @throws FileProcessingException  if the file cannot be read
     */
    ContainerHeader readHeader() {
        return access(path, () -> engine.readHeader(input, length));
    }

    /**
     * Validates the structure and opens the encrypted payload.
     *
     * @param passphrase the passphrase
     * @param monitor    the receiver of progress
     * @return the reader for the manifest and contents
     * @throws CipherException if the passphrase is wrong or the container is invalid
     */
    ContainerReader unlock(Passphrase passphrase, OperationMonitor monitor) {
        monitor.enterPhase(OperationPhase.DERIVING_KEY);
        var header = readHeader();
        return access(path, () -> engine.open(header, passphrase, EncryptedPayload.following(input, length)));
    }

    /**
     * Confirms that the payload is complete and authentic up to its end.
     *
     * @param reader the reader after all contents were consumed
     * @throws CipherException if the payload was modified or truncated
     */
    void verifyEnd(ContainerReader reader) {
        access(path, () -> {
            reader.verifyEnd();
            return reader;
        });
    }

    /**
     * Authenticates the complete contents. Decrypted data is discarded and never written to disk.
     *
     * @param passphrase the passphrase
     * @param monitor    the receiver of progress
     * @param phase      the phase to report while the contents are read
     * @return the manifest, which is returned only if every byte authenticated
     * @throws CipherException if the container is not authentic, or the operation fails or is cancelled
     */
    Manifest authenticate(Passphrase passphrase, OperationMonitor monitor, OperationPhase phase) {
        var reader = unlock(passphrase, monitor);
        var manifest = reader.manifest();

        monitor.enterPhase(phase, manifest.totalSize());
        new ContentCopier(monitor).discardFromContainer(new Endpoint<>(reader.contents(), path), manifest.totalSize());
        verifyEnd(reader);
        return manifest;
    }

    private static <T> T access(Path path, FileAccess<T> access) {
        try {
            return access.perform();
        } catch (IOException e) {
            throw new FileProcessingException(e, path);
        }
    }

    /**
     * An access to the container that the filesystem can interrupt.
     */
    @FunctionalInterface
    private interface FileAccess<T> {

        T perform() throws IOException;
    }
}
