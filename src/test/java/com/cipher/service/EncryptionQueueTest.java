package com.cipher.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EncryptionQueueTest {

    @TempDir
    private Path root;
    private Path directory;
    private Path nestedFile;
    private final EncryptionQueue queue = new EncryptionQueue();

    @BeforeEach
    void createFiles() throws IOException {
        directory = Files.createDirectory(root.resolve("docs"));
        nestedFile = Files.writeString(directory.resolve("a.txt"), "a");
    }

    @Test
    void repeatedItemIsIgnored() {
        int alreadyCovered = queue.add(List.of(nestedFile, nestedFile));

        assertEquals(1, alreadyCovered);
        assertEquals(1, queue.items().size());
    }

    @Test
    void directoryAbsorbsNestedItems() {
        queue.add(List.of(nestedFile));
        queue.add(List.of(directory));

        assertEquals(List.of(new QueueItem(directory, true)), queue.items());
        assertEquals(1, queue.add(List.of(nestedFile)));
    }

    @Test
    void directoryAbsorbsItemsOfSameSelection() {
        int alreadyCovered = queue.add(List.of(nestedFile, directory, nestedFile));

        assertEquals(List.of(new QueueItem(directory, true)), queue.items());
        assertEquals(1, alreadyCovered);
    }

    @Test
    void thousandsOfItemsAreAddedQuickly() {
        List<Path> paths = IntStream.range(0, 30_000).mapToObj(i -> directory.resolve("photo" + i)).toList();

        assertTimeout(Duration.ofSeconds(10), () -> queue.add(paths));

        assertEquals(paths, queue.items().stream().map(QueueItem::path).toList());
    }

    @Test
    void siblingWithCommonPrefixIsNotCovered() {
        queue.add(List.of(directory, root.resolve("docs-old")));

        assertEquals(2, queue.items().size());
    }

    @Test
    void removedItemsLeaveQueue() {
        queue.add(List.of(directory));

        queue.remove(queue.items());

        assertTrue(queue.items().isEmpty());
    }
}
