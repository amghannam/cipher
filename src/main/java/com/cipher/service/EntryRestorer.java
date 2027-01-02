package com.cipher.service;

import com.cipher.container.Manifest;
import com.cipher.container.ManifestEntry;
import com.cipher.exception.CipherException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import com.cipher.service.ContentCopier.Endpoint;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Writes the selected entries of a container into a directory.
 */
final class EntryRestorer {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntryRestorer.class);

    private final Path directory;
    private final Manifest selected;
    private final ContentCopier copier;

    /**
     * Creates a restorer.
     *
     * @param directory the existing, empty directory to write to
     * @param selected  the entries to restore
     * @param copier    the copier, which reports progress and honors cancellation
     */
    EntryRestorer(Path directory, Manifest selected, ContentCopier copier) {
        this.directory = directory;
        this.selected = selected;
        this.copier = copier;
    }

    /**
     * Reads all contents in order, because the complete container has to be authenticated even if only a part of it is
     * restored.
     *
     * @param complete all entries of the container
     * @param contents the decrypted contents of the container
     * @throws CipherException if reading or writing fails, or if the operation is cancelled
     */
    void restore(Manifest complete, Endpoint<InputStream> contents) {
        Set<ManifestEntry> wanted = Set.copyOf(selected.entries());
        for (var entry : complete.entries()) {
            if (wanted.contains(entry)) {
                restoreEntry(entry, contents);
            } else {
                copier.discardFromContainer(contents, entry.size());
            }
        }
    }

    /**
     * Restores the modification times of directories. This has to happen last, because every new file changes the time
     * of the directory that contains it.
     */
    void restoreDirectoryTimes() {
        List<ManifestEntry> deepestFirst = selected.entries().reversed();
        for (var entry : deepestFirst) {
            if (!entry.isFile()) {
                restoreTime(entry, resolve(entry, directory));
            }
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

    /**
     * Returns where an entry belongs.
     *
     * @param entry the entry
     * @param root  the directory that holds the contents of the container
     * @return the path inside the directory
     * @throws ContainerFormatException if the path would leave the directory
     */
    static Path resolve(ManifestEntry entry, Path root) {
        try {
            return entry.path().resolveAgainst(root);
        } catch (IllegalArgumentException _) {
            throw new ContainerFormatException(ContainerProblem.MALFORMED);
        }
    }

    private void restoreEntry(ManifestEntry entry, Endpoint<InputStream> contents) {
        Path output = resolve(entry, directory);
        try {
            if (entry.isFile()) {
                restoreFile(entry, output, contents);
            } else {
                Files.createDirectory(output);
            }
        } catch (IOException e) {
            throw DiskSpace.explainWriteFailure(e, output);
        }
    }

    private void restoreFile(ManifestEntry entry, Path output, Endpoint<InputStream> contents) throws IOException {
        try (var stream = Files.newOutputStream(output, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            copier.copyFromContainer(contents, new Endpoint<>(stream, output), entry.size());
        }

        restoreTime(entry, output);
    }
}
