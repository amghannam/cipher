package com.cipher.service;

import com.cipher.container.ContainerEngine;
import com.cipher.container.EntryPath;
import com.cipher.container.Manifest;
import com.cipher.container.ManifestEntry;
import com.cipher.exception.CipherException;
import com.cipher.exception.LeftoverOutputException;
import com.cipher.operation.OperationMonitor;
import com.cipher.operation.OperationPhase;
import com.cipher.service.ContentCopier.Endpoint;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Restores the contents of containers, either completely or in part.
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
     * @throws CipherException if the operation fails or is cancelled. Temporary output is then deleted. If that is not
     *                         possible, a suppressed {@link LeftoverOutputException} reports what remains
     */
    public DecryptionResult decrypt(DecryptionRequest request, OperationMonitor monitor) {
        try (var container = ContainerFile.open(engine, request.container())) {
            return restore(container, request, monitor);
        }
    }

    private static DecryptionResult restore(
            ContainerFile container, DecryptionRequest request, OperationMonitor monitor) {
        var reader = container.unlock(request.passphrase(), monitor);
        var manifest = request.contents().applyTo(reader.manifest(), request.container());
        try (var staging = StagingDirectory.create(request.destination())) {
            DiskSpace.require(request.destination(), manifest.totalSize());
            FileSizeLimit.require(request.destination(), largestFile(manifest));

            monitor.enterPhase(OperationPhase.PROCESSING, reader.manifest().totalSize());
            var contents = new Endpoint<InputStream>(reader.contents(), request.container());
            var restorer = new EntryRestorer(staging.location(), manifest, new ContentCopier(monitor));
            restorer.restore(reader.manifest(), contents);
            container.verifyEnd(reader);

            monitor.enterPhase(OperationPhase.FINALIZING);
            restorer.restoreDirectoryTimes();
            Path directory = staging.commit(directoryNameFor(request.container()));
            return new DecryptionResult(
                    directory, onlyItem(manifest, directory), manifest.entries().size(), manifest.totalSize());
        }
    }

    private static long largestFile(Manifest manifest) {
        return manifest.entries().stream().mapToLong(ManifestEntry::size).max().orElse(0);
    }

    private static Optional<Path> onlyItem(Manifest manifest, Path root) {
        List<ManifestEntry> topLevel =
                manifest.entries().stream().filter(entry -> entry.path().parent().isEmpty()).toList();
        return topLevel.size() == 1 ? Optional.of(EntryRestorer.resolve(topLevel.getFirst(), root)) : Optional.empty();
    }

    private static String directoryNameFor(Path container) {
        var name = FilenameParts.of(container.getFileName().toString()).stem();
        return EntryPath.isSafeName(name) ? name : FALLBACK_DIRECTORY_NAME;
    }
}
