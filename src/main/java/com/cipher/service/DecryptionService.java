package com.cipher.service;

import com.cipher.container.ContainerEngine;
import com.cipher.container.EntryPath;
import com.cipher.container.Manifest;
import com.cipher.container.ManifestEntry;
import com.cipher.exception.CipherException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import com.cipher.exception.LeftoverOutputException;
import com.cipher.operation.OperationMonitor;
import com.cipher.operation.OperationPhase;
import com.cipher.service.ContentCopier.Endpoint;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Restores the contents of containers, either completely or in part.
 *
 * <p>Contents are restored into a staging directory and become visible under their final name only after the whole
 * container has authenticated. Existing files are never overwritten.
 */
public final class DecryptionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(DecryptionService.class);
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

    /**
     * Restores the modification time, as far as the drive permits it. Some refuse certain times, or changes by anyone
     * but the owner. The contents are complete nevertheless, so this is no reason to discard them.
     *
     * @param entry  the entry with the original time
     * @param output the restored file or directory
     */
    static void restoreTime(ManifestEntry entry, Path output) {
        try {
            Files.setLastModifiedTime(output, FileTime.fromMillis(entry.lastModifiedMillis()));
        } catch (IOException e) {
            LOGGER.debug("A modification time could not be restored ({})", e.getClass().getSimpleName());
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
            var target = new Target(staging.location(), Set.copyOf(manifest.entries()), new ContentCopier(monitor));
            restoreEntries(reader.manifest(), contents, target);
            container.verifyEnd(reader);

            monitor.enterPhase(OperationPhase.FINALIZING);
            restoreDirectoryTimes(manifest, staging.location());
            Path directory = staging.commit(directoryNameFor(request.container()));
            return new DecryptionResult(
                    directory, onlyItem(manifest, directory), manifest.entries().size(), manifest.totalSize());
        }
    }

    /**
     * Reads all contents in order, because the complete container has to be authenticated even if only a part of it is
     * restored.
     */
    private static void restoreEntries(Manifest manifest, Endpoint<InputStream> contents, Target target) {
        for (var entry : manifest.entries()) {
            if (target.entries().contains(entry)) {
                restoreEntry(entry, contents, target);
            } else {
                target.copier().discardFromContainer(contents, entry.size());
            }
        }
    }

    private static void restoreEntry(ManifestEntry entry, Endpoint<InputStream> contents, Target target) {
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

    private static void restoreFile(
            ManifestEntry entry, Path output, Endpoint<InputStream> contents, ContentCopier copier)
            throws IOException {
        try (var stream = Files.newOutputStream(output, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            copier.copyFromContainer(contents, new Endpoint<>(stream, output), entry.size());
        }

        restoreTime(entry, output);
    }

    private static void restoreDirectoryTimes(Manifest manifest, Path root) {
        List<ManifestEntry> deepestFirst = manifest.entries().reversed();
        for (var entry : deepestFirst) {
            if (!entry.isFile()) {
                restoreTime(entry, resolve(entry, root));
            }
        }
    }

    private static long largestFile(Manifest manifest) {
        return manifest.entries().stream().mapToLong(ManifestEntry::size).max().orElse(0);
    }

    private static Optional<Path> onlyItem(Manifest manifest, Path root) {
        List<ManifestEntry> topLevel =
                manifest.entries().stream().filter(entry -> entry.path().parent().isEmpty()).toList();
        return topLevel.size() == 1 ? Optional.of(resolve(topLevel.getFirst(), root)) : Optional.empty();
    }

    private static Path resolve(ManifestEntry entry, Path root) {
        try {
            return entry.path().resolveAgainst(root);
        } catch (IllegalArgumentException _) {
            throw new ContainerFormatException(ContainerProblem.MALFORMED);
        }
    }

    private static String directoryNameFor(Path container) {
        var name = FilenameParts.of(container.getFileName().toString()).stem();
        return EntryPath.isSafeName(name) ? name : FALLBACK_DIRECTORY_NAME;
    }

    private record Target(Path directory, Set<ManifestEntry> entries, ContentCopier copier) {
    }
}
