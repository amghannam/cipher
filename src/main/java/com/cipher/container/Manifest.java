package com.cipher.container;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The ordered list of everything stored in a container.
 *
 * <p>A manifest guarantees that no two paths collide on a case-insensitive filesystem, that every entry follows the
 * directory that contains it, and that the combined size of all files can be represented. File contents follow the
 * manifest in the payload, in the same order.
 */
public final class Manifest {

    private final List<ManifestEntry> entries;
    private final long totalSize;

    /**
     * Creates a manifest.
     *
     * @param entries the entries in storage order
     * @throws IllegalArgumentException if the entries violate a manifest guarantee
     */
    public Manifest(List<ManifestEntry> entries) {
        this.entries = List.copyOf(entries);
        requireConsistentHierarchy(this.entries);
        this.totalSize = sumSizes(this.entries);
    }

    /**
     * Returns the entries in storage order.
     *
     * @return an immutable list
     */
    public List<ManifestEntry> entries() {
        return entries;
    }

    /**
     * Returns the combined size of all files.
     *
     * @return the number of content bytes
     */
    public long totalSize() {
        return totalSize;
    }

    private static void requireConsistentHierarchy(List<ManifestEntry> entries) {
        Map<String, EntryType> knownPaths = HashMap.newHashMap(entries.size());
        for (ManifestEntry entry : entries) {
            Optional<EntryPath> parent = entry.path().parent();

            if (parent.isPresent() && knownPaths.get(parent.get().caseInsensitiveKey()) != EntryType.DIRECTORY) {
                throw new IllegalArgumentException("An entry does not follow its parent directory");
            }

            if (knownPaths.put(entry.path().caseInsensitiveKey(), entry.type()) != null) {
                throw new IllegalArgumentException("Two entries have the same path");
            }
        }
    }

    private static long sumSizes(List<ManifestEntry> entries) {
        try {
            return entries.stream().mapToLong(ManifestEntry::size).reduce(0, Math::addExact);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("The combined size is too large", e);
        }
    }
}
