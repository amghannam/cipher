package com.cipher.service;

import com.cipher.container.EntryPath;
import com.cipher.container.Manifest;
import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * The part of a container that should be restored. A selected directory stands for everything inside it.
 */
public final class ContentSelection {

    private static final ContentSelection EVERYTHING = new ContentSelection(Set.of());

    private final Set<EntryPath> selected;

    private ContentSelection(Set<EntryPath> selected) {
        this.selected = selected;
    }

    /**
     * Returns the selection of the complete contents.
     *
     * @return the selection
     */
    public static ContentSelection everything() {
        return EVERYTHING;
    }

    /**
     * Returns a selection of files and directories.
     *
     * @param paths the locations inside the container
     * @return the selection
     * @throws IllegalArgumentException if nothing is selected
     */
    public static ContentSelection of(Collection<EntryPath> paths) {
        if (paths.isEmpty()) {
            throw new IllegalArgumentException("At least one item is required");
        }

        return new ContentSelection(Set.copyOf(paths));
    }

    /**
     * Returns the entries to restore: the selected ones, everything inside them, and the directories that lead to them.
     *
     * @param manifest  the contents of the container
     * @param container the container to name in failure reports
     * @return the remaining manifest in the same order
     * @throws FileProcessingException if the container does not hold all selected items
     */
    Manifest applyTo(Manifest manifest, Path container) {
        if (selected.isEmpty()) {
            return manifest;
        }

        Set<EntryPath> restored = selectedWithin(manifest);
        if (!restored.containsAll(selected)) {
            throw new FileProcessingException(FileProblem.SELECTION_OUTDATED, container);
        }

        restored.addAll(leadingDirectories());
        return new Manifest(manifest.entries().stream().filter(entry -> restored.contains(entry.path())).toList());
    }

    /**
     * Finds the selected entries and everything inside them. Directories precede their contents in every manifest.
     */
    private Set<EntryPath> selectedWithin(Manifest manifest) {
        Set<EntryPath> found = new HashSet<>();
        for (var entry : manifest.entries()) {
            boolean inside = entry.path().parent().filter(found::contains).isPresent();
            if (inside || selected.contains(entry.path())) {
                found.add(entry.path());
            }
        }

        return found;
    }

    private Set<EntryPath> leadingDirectories() {
        Set<EntryPath> directories = new HashSet<>();
        for (var path : selected) {
            Optional<EntryPath> parent = path.parent();
            while (parent.isPresent() && directories.add(parent.get())) {
                parent = parent.get().parent();
            }
        }

        return directories;
    }
}
