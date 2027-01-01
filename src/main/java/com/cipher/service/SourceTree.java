package com.cipher.service;

import com.cipher.container.Manifest;
import com.cipher.container.ManifestEntry;

import java.nio.file.Path;
import java.util.List;

/**
 * The result of scanning a selection of files and directories.
 *
 * @param manifest     the description of everything to store
 * @param files        the files to read, in manifest order
 * @param skippedLinks the number of links and special files inside directories that were left out
 */
public record SourceTree(Manifest manifest, List<SourceFile> files, int skippedLinks) {

    /**
     * Creates a source tree.
     */
    public SourceTree {
        files = List.copyOf(files);
    }

    /**
     * A file on disk together with its manifest entry.
     *
     * @param path  the location of the file
     * @param entry the metadata recorded during the scan
     */
    public record SourceFile(Path path, ManifestEntry entry) {
    }
}
