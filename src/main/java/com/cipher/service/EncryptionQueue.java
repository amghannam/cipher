package com.cipher.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * The selection of files and directories for the next container.
 *
 * <p>An item is never stored twice: adding a directory absorbs queued items inside it, and items inside a queued
 * directory are not added again. A queue is confined to one thread.
 */
public final class EncryptionQueue {

    private final Map<Path, QueueItem> items = new LinkedHashMap<>();

    /**
     * Returns the queued items in the order in which they were added.
     *
     * @return an immutable snapshot
     */
    public List<QueueItem> items() {
        return List.copyOf(items.values());
    }

    /**
     * Adds files and directories.
     *
     * @param paths the items to add
     * @return the number of items that were left out because the queue already covers them
     */
    public int add(Collection<Path> paths) {
        int alreadyCovered = 0;
        for (var path : paths) {
            var normalized = path.toAbsolutePath().normalize();

            if (covers(normalized)) {
                alreadyCovered++;
            } else {
                items.put(normalized, new QueueItem(normalized, Files.isDirectory(normalized)));
            }
        }

        items.keySet().removeIf(path -> path.getParent() != null && covers(path.getParent()));

        return alreadyCovered;
    }

    /**
     * Removes items. Items that are not queued are ignored.
     *
     * @param removed the items to remove
     */
    public void remove(Collection<QueueItem> removed) {
        removed.forEach(item -> items.remove(item.path()));
    }

    /**
     * Removes all items.
     */
    public void clear() {
        items.clear();
    }

    /**
     * Looks up the path and the directories above it, which stays fast for thousands of items.
     */
    private boolean covers(Path path) {
        return Stream.iterate(path, Objects::nonNull, Path::getParent).anyMatch(items::containsKey);
    }
}
