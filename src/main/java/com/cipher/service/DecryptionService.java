package com.cipher.service;

import com.cipher.container.ContainerEngine;
import com.cipher.container.ContainerReader;
import com.cipher.container.EntryPath;
import com.cipher.container.Manifest;
import com.cipher.container.ManifestEntry;
import com.cipher.exception.CipherException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import com.cipher.operation.OperationMonitor;
import com.cipher.operation.OperationPhase;
import com.cipher.service.ContentCopier.Endpoint;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.util.List;

/**
 * Restores the contents of containers.
 *
 * <p>Contents are restored into a staging directory and become visible under their final name only after the whole
 * container has authenticated. Existing files are never overwritten.
 */
public final class DecryptionService {

    private static final String FALLBACK_DIRECTORY_NAME = "Decrypted files";

    private final ContainerEngine engine;

    /**
     * Creates the service.
     *
     * @param engine the container engine
     */
    public DecryptionService(ContainerEngine engine) {
        this.engine = engine;
    }

    /**
     * Decrypts a container into a new directory that is named after the container.
     *
     * @param request the container, destination, and passphrase
     * @param monitor the receiver of progress and source of cancellation requests
     * @return the result
     * @throws CipherException if the operation fails or is cancelled, in which case no output remains
     */
    public DecryptionResult decrypt(DecryptionRequest request, OperationMonitor monitor) {
        try (ContainerFile container = ContainerFile.open(engine, request.container())) {
            monitor.enterPhase(OperationPhase.DERIVING_KEY);
            return restore(container, request, monitor);
        }
    }

    private static DecryptionResult restore(
            ContainerFile container, DecryptionRequest request, OperationMonitor monitor) {
        ContainerReader reader = container.unlock(request.passphrase());
        Manifest manifest = reader.manifest();
        try (StagingDirectory staging = StagingDirectory.create(request.destination())) {
            DiskSpace.require(request.destination(), manifest.totalSize());

            monitor.startProcessing(manifest.totalSize());
            restoreEntries(reader, request.container(), new Target(staging.location(), new ContentCopier(monitor)));
            container.verifyEnd(reader);

            monitor.enterPhase(OperationPhase.FINALIZING);
            restoreDirectoryTimes(manifest, staging.location());
            Path directory = staging.commit(directoryNameFor(request.container()));
            return new DecryptionResult(directory, manifest.entries().size(), manifest.totalSize());
        }
    }

    private static void restoreEntries(ContainerReader reader, Path container, Target target) {
        Endpoint<InputStream> contents = new Endpoint<>(reader.contents(), container);
        for (ManifestEntry entry : reader.manifest().entries()) {
            Path output = resolve(entry, target.directory());
            try {
                if (entry.isFile()) {
                    restoreFile(entry, output, contents, target.copier());
                } else {
                    Files.createDirectory(output);
                }
            } catch (IOException e) {
                throw DiskSpace.explainWriteFailure(e, output);
            }
        }
    }

    private static void restoreFile(
            ManifestEntry entry, Path output, Endpoint<InputStream> contents, ContentCopier copier)
            throws IOException {
        try (OutputStream stream =
                     Files.newOutputStream(output, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            if (!copier.copy(contents, new Endpoint<>(stream, output), entry.size())) {
                throw new ContainerFormatException(ContainerProblem.TRUNCATED);
            }
        }

        Files.setLastModifiedTime(output, FileTime.fromMillis(entry.lastModifiedMillis()));
    }

    private static void restoreDirectoryTimes(Manifest manifest, Path root) {
        List<ManifestEntry> deepestFirst = manifest.entries().reversed();
        for (ManifestEntry entry : deepestFirst) {
            if (!entry.isFile()) {
                Path directory = resolve(entry, root);
                try {
                    Files.setLastModifiedTime(directory, FileTime.fromMillis(entry.lastModifiedMillis()));
                } catch (IOException e) {
                    throw DiskSpace.explainWriteFailure(e, directory);
                }
            }
        }
    }

    private static Path resolve(ManifestEntry entry, Path root) {
        try {
            return entry.path().resolveAgainst(root);
        } catch (IllegalArgumentException _) {
            throw new ContainerFormatException(ContainerProblem.MALFORMED);
        }
    }

    private static String directoryNameFor(Path container) {
        String filename = container.getFileName().toString();
        int extensionStart = filename.lastIndexOf('.');
        String name = extensionStart > 0 ? filename.substring(0, extensionStart) : filename;
        return EntryPath.isSafeName(name) ? name : FALLBACK_DIRECTORY_NAME;
    }

    private record Target(Path directory, ContentCopier copier) {
    }
}
