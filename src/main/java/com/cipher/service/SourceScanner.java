package com.cipher.service;

import com.cipher.container.EntryPath;
import com.cipher.container.EntryType;
import com.cipher.container.Manifest;
import com.cipher.container.ManifestCodec;
import com.cipher.container.ManifestEntry;
import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.CancellationToken;
import com.cipher.service.SourceTree.SourceFile;
import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Enumerates selected files and directories and assigns their paths inside a container.
 *
 * <p>Links and junctions are never followed. Those found inside a directory are counted so that the user can be told,
 * and a link that was selected directly is rejected. A file that cannot be examined stops the scan, because leaving it
 * out silently would produce an incomplete container. Instances are stateless and thread-safe.
 */
public final class SourceScanner {

    /**
     * Scans a selection.
     *
     * <p>Selected items that share a name receive numbered names inside the container.
     *
     * @param selections   the selected files and directories
     * @param cancellation the signal that stops the scan
     * @return the files to store
     * @throws FileProcessingException if an item cannot be read or stored
     */
    public SourceTree scan(List<Path> selections, CancellationToken cancellation) {
        Scan scan = new Scan(cancellation);
        selections.forEach(scan::addSelection);
        Manifest manifest = new Manifest(scan.entries);

        if (!ManifestCodec.isWithinLimits(manifest)) {
            throw new FileProcessingException(FileProblem.TOO_MANY_ENTRIES, selections.getFirst());
        }

        return new SourceTree(manifest, scan.files, scan.skippedLinks);
    }

    /**
     * The state of one scan.
     */
    private static final class Scan {

        private final CancellationToken cancellation;
        private final List<ManifestEntry> entries = new ArrayList<>();
        private final List<SourceFile> files = new ArrayList<>();
        private final Set<String> topLevelNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        private int skippedLinks;

        private Scan(CancellationToken cancellation) {
            this.cancellation = cancellation;
        }

        private void addSelection(Path selection) {
            Path source = selection.toAbsolutePath().normalize();
            FileKind kind = FileKind.of(source, attributesOf(source));
            requireStorable(source, kind);
            add(source, EntryPath.parse(reserveName(source.getFileName().toString(), kind)));
        }

        private static void requireStorable(Path source, FileKind kind) {
            if (kind == FileKind.UNSUPPORTED) {
                throw new FileProcessingException(FileProblem.UNSUPPORTED_FILE_TYPE, source);
            }

            if (source.getFileName() == null || !EntryPath.isSafeName(source.getFileName().toString())) {
                throw new FileProcessingException(FileProblem.UNSUPPORTED_NAME, source);
            }
        }

        /**
         * Reserves a name at the top level of the container, which is numbered if another selection has the same name.
         */
        private String reserveName(String name, FileKind kind) {
            String uniqueName = kind == FileKind.DIRECTORY
                    ? NumberedName.forDirectory(name, topLevelNames::contains)
                    : NumberedName.forFile(name, topLevelNames::contains);
            topLevelNames.add(uniqueName);
            return uniqueName;
        }

        private void add(Path source, EntryPath path) {
            cancellation.throwIfCancelled();
            BasicFileAttributes attributes = attributesOf(source);
            switch (FileKind.of(source, attributes)) {
                case FILE -> addFile(source, path, attributes);
                case DIRECTORY -> addDirectory(source, path, attributes);
                case UNSUPPORTED -> skippedLinks++;
            }

            if (entries.size() > ManifestCodec.MAXIMUM_ENTRIES) {
                throw new FileProcessingException(FileProblem.TOO_MANY_ENTRIES, source);
            }
        }

        private void addFile(Path source, EntryPath path, BasicFileAttributes attributes) {
            long lastModified = attributes.lastModifiedTime().toMillis();
            ManifestEntry entry = new ManifestEntry(EntryType.FILE, path, attributes.size(), lastModified);
            entries.add(entry);
            files.add(new SourceFile(source, entry));
        }

        private void addDirectory(Path source, EntryPath path, BasicFileAttributes attributes) {
            long lastModified = attributes.lastModifiedTime().toMillis();
            entries.add(new ManifestEntry(EntryType.DIRECTORY, path, 0, lastModified));

            Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Path child : childrenOf(source)) {
                if (!names.add(child.getFileName().toString())) {
                    throw new FileProcessingException(FileProblem.DUPLICATE_NAME, child);
                }

                add(child, childPath(path, child));
            }
        }

        private static EntryPath childPath(EntryPath parent, Path child) {
            try {
                return parent.child(child.getFileName().toString());
            } catch (IllegalArgumentException _) {
                throw new FileProcessingException(FileProblem.UNSUPPORTED_NAME, child);
            }
        }

        private static List<Path> childrenOf(Path directory) {
            List<Path> children = new ArrayList<>();
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory)) {
                stream.forEach(children::add);
            } catch (DirectoryIteratorException e) {
                throw new FileProcessingException(e.getCause(), directory);
            } catch (IOException e) {
                throw new FileProcessingException(e, directory);
            }

            children.sort(null);
            return children;
        }

        private static BasicFileAttributes attributesOf(Path path) {
            try {
                return FileKind.readAttributes(path);
            } catch (IOException e) {
                throw new FileProcessingException(e, path);
            }
        }
    }
}
