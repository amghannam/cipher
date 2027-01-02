package com.cipher.ui;

import com.cipher.service.EncryptionQueue;
import com.cipher.service.QueueItem;
import com.cipher.service.SourceScanner;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.application.Platform;

/**
 * An encryption queue that measures its items in the background.
 *
 * <p>Every item is measured once, when it joins the queue. Removing an item stops its measurement.
 */
final class MeasuredQueue {

    private final EncryptionQueue queue = new EncryptionQueue();
    private final SourceScanner scanner;
    private final Runnable measurementListener;
    private List<QueueRow> rows = List.of();
    private boolean notifying;

    /**
     * Creates an empty queue.
     *
     * @param scanner             the scanner that measures the items
     * @param measurementListener the callback after measurements have finished or failed
     */
    MeasuredQueue(SourceScanner scanner, Runnable measurementListener) {
        this.scanner = scanner;
        this.measurementListener = measurementListener;
    }

    /**
     * Returns the items with the measurements known so far.
     *
     * @return an immutable list in queue order
     */
    List<QueueRow> rows() {
        return rows;
    }

    /**
     * Returns the combined measurements known so far.
     *
     * @return the totals
     */
    QueueRow.Totals totals() {
        return rows.stream().flatMap(row -> row.totals().stream())
                .reduce(QueueRow.Totals.NONE, QueueRow.Totals::plus);
    }

    /**
     * Adds files and directories.
     *
     * @param paths the items to add
     * @return the number of paths that the queue already contained
     */
    int add(Collection<Path> paths) {
        int alreadyCovered = queue.add(paths);
        synchronize();
        return alreadyCovered;
    }

    /**
     * Removes items.
     *
     * @param items the items to remove
     */
    void remove(Collection<QueueItem> items) {
        queue.remove(items);
        synchronize();
    }

    /**
     * Removes all items.
     */
    void clear() {
        queue.clear();
        synchronize();
    }

    /**
     * Brings the rows in line with the queue. Items that stay in the queue keep their measurements.
     */
    private void synchronize() {
        Map<QueueItem, QueueRow> existing =
                rows.stream().collect(Collectors.toMap(QueueRow::item, Function.identity()));
        List<QueueRow> added = new ArrayList<>();
        List<QueueRow> current = new ArrayList<>();
        for (var item : queue.items()) {
            QueueRow row = existing.remove(item);
            if (row == null) {
                row = new QueueRow(item);
                added.add(row);
            }

            current.add(row);
        }

        rows = List.copyOf(current);
        existing.values().forEach(row -> row.measurement().cancel());
        added.forEach(this::measure);
    }

    private void measure(QueueRow row) {
        BackgroundTasks.run(
                () -> scanner.scan(List.of(row.item().path()), row.measurement()),
                tree -> {
                    row.complete(tree);
                    notifyOnce();
                },
                failure -> {
                    row.fail(failure);
                    notifyOnce();
                });
    }

    /**
     * Combines the notifications for measurements that end at almost the same time. Updating the view for each of
     * thousands of files would block it.
     */
    private void notifyOnce() {
        if (!notifying) {
            notifying = true;
            Platform.runLater(() -> {
                notifying = false;
                measurementListener.run();
            });
        }
    }
}
