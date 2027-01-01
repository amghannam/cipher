package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.service.SourceScanner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeasuredQueueTest {

    @TempDir
    private Path directory;
    private Path folder;
    private Path file;
    private final BooleanProperty measured = new SimpleBooleanProperty();
    private final MeasuredQueue queue = new MeasuredQueue(new SourceScanner(), this::updateMeasured);

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        FxToolkit.start();
    }

    @BeforeEach
    void createFiles() throws Exception {
        folder = Files.createDirectory(directory.resolve("folder"));
        Files.writeString(folder.resolve("a.txt"), "123");
        Files.writeString(folder.resolve("b.txt"), "4567");
        file = Files.writeString(directory.resolve("c.txt"), "89");
    }

    @Test
    void totalsCombineAllItems() throws Exception {
        add(folder, file);

        assertEquals(new QueueRow.Totals(3, 9, 0), FxToolkit.call(queue::totals));
    }

    @Test
    void remainingItemsKeepTheirMeasurements() throws Exception {
        add(folder, file);
        QueueRow removed = FxToolkit.call(() -> queue.rows().getFirst());
        QueueRow kept = FxToolkit.call(() -> queue.rows().getLast());

        FxToolkit.run(() -> queue.remove(List.of(removed.item())));

        assertEquals(1, FxToolkit.call(() -> queue.rows().size()));
        assertSame(kept, FxToolkit.call(() -> queue.rows().getFirst()));
        assertFalse(FxToolkit.call(kept::isMeasuring));
        assertEquals(new QueueRow.Totals(1, 2, 0), FxToolkit.call(queue::totals));
    }

    @Test
    void coveredItemsAreCountedButNotAdded() throws Exception {
        add(folder);

        assertEquals(1, FxToolkit.call(() -> queue.add(List.of(folder.resolve("a.txt")))));
        assertEquals(1, FxToolkit.call(() -> queue.rows().size()));
    }

    @Test
    void missingItemReportsFailure() throws Exception {
        add(directory.resolve("missing"));

        assertTrue(FxToolkit.call(() -> queue.rows().getFirst().failure().isPresent()));
        assertEquals(QueueRow.Totals.NONE, FxToolkit.call(queue::totals));
    }

    private void add(Path... paths) throws Exception {
        FxToolkit.run(() -> queue.add(List.of(paths)));
        FxToolkit.await(() -> measured);
    }

    private void updateMeasured() {
        measured.set(queue.rows().stream().noneMatch(QueueRow::isMeasuring));
    }
}
