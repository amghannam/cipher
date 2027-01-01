package com.cipher.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The selection of files and directories for the next container.
 *
 * <p>An item is never stored twice: adding a directory absorbs queued items inside it, and items inside a queued
 * directory are not added again. A queue is confined to one thread.
 */
public final class EncryptionQueue {

    private final List<QueueItem> items = new ArrayList<>();

    /**
     * Returns the queued items in the order in which they were added.
     *
     * @return an immutable snapshot
     */
    public List<QueueItem> items() {
        return List.copyOf(items);
    }

    /**
     * Adds files and directories.
     *
     * @param paths the items to add
     * @return the number of items that were left out because the queue already covers them
     */
    public int add(Collection<Path> paths) {
        int alreadyCovered = 0;
        for (Path path : paths) {
            Path normalized = path.toAbsolutePath().normalize();

            if (covers(normalized)) {
                alreadyCovered++;
            } else {
                items.removeIf(item -> item.path().startsWith(normalized));
                items.add(new QueueItem(normalized, Files.isDirectory(normalized)));
            }
        }

        return alreadyCovered;
    }

    /**
     * Removes items. Items that are not queued are ignored.
     *
     * @param removed the items to remove
     */
    public void remove(Collection<QueueItem> removed) {
        items.removeAll(removed);
    }

    /**
     * Removes all items.
     */
    public void clear() {
        items.clear();
    }

    private boolean covers(Path path) {
        return items.stream().anyMatch(item -> path.startsWith(item.path()));
    }
}
