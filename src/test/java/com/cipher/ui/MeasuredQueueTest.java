package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.service.SourceScanner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FxToolkitExtension.class)
class MeasuredQueueTest {

    @TempDir
    private Path directory;
    private Path folder;
    private Path file;
    private final BooleanProperty measured = new SimpleBooleanProperty();
    private final MeasuredQueue queue = new MeasuredQueue(new SourceScanner(), this::updateMeasured);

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

        assertEquals(new QueueRow.Totals(3, 9, 0), totals());
    }

    @Test
    void remainingItemsKeepTheirMeasurements() throws Exception {
        add(folder, file);
        QueueRow removed = rows().getFirst();
        QueueRow kept = rows().getLast();

        FxToolkit.run(() -> queue.remove(List.of(removed.item())));

        assertEquals(1, rows().size());
        assertSame(kept, rows().getFirst());
        assertFalse(FxToolkit.call(kept::isMeasuring));
        assertEquals(new QueueRow.Totals(1, 2, 0), totals());
    }

    @Test
    void coveredItemsAreCountedButNotAdded() throws Exception {
        add(folder);

        assertEquals(1, FxToolkit.call(() -> queue.add(List.of(folder.resolve("a.txt")))));
        assertEquals(1, rows().size());
    }

    @Test
    void missingItemReportsFailure() throws Exception {
        add(directory.resolve("missing"));

        assertTrue(rows().getFirst().failure().isPresent());
        assertEquals(QueueRow.Totals.NONE, totals());
    }

    private void add(Path... paths) throws Exception {
        FxToolkit.run(() -> queue.add(List.of(paths)));
        FxToolkit.await(() -> measured);
    }

    private List<QueueRow> rows() throws Exception {
        return FxToolkit.call(() -> List.copyOf(queue.rows()));
    }

    private QueueRow.Totals totals() throws Exception {
        return FxToolkit.call(queue::totals);
    }

    private void updateMeasured() {
        measured.set(queue.rows().stream().noneMatch(QueueRow::isMeasuring));
    }
}
