package com.cipher.ui;

import com.cipher.operation.CancellationToken;
import com.cipher.operation.FailureDescription;
import com.cipher.service.QueueItem;
import com.cipher.service.SourceTree;
import java.util.Comparator;
import java.util.Optional;

/**
 * A queued item together with the result of measuring it in the background.
 */
final class QueueRow {

    static final Comparator<QueueRow> BY_NAME =
            Comparator.comparing(row -> row.item().name(), String.CASE_INSENSITIVE_ORDER);
    static final Comparator<QueueRow> BY_FILES =
            Comparator.comparing(row -> row.totals().map(Totals::files).orElse(-1));
    static final Comparator<QueueRow> BY_SIZE =
            Comparator.comparing(row -> row.totals().map(Totals::bytes).orElse(-1L));

    private final QueueItem item;
    private final CancellationToken measurement = new CancellationToken();
    private Totals totals;
    private FailureDescription failure;

    QueueRow(QueueItem item) {
        this.item = item;
    }

    /**
     * The measured contents of one or more items.
     *
     * @param files        the number of files
     * @param bytes        the combined file size
     * @param skippedLinks the number of links that will be left out
     */
    record Totals(int files, long bytes, int skippedLinks) {

        static final Totals NONE = new Totals(0, 0, 0);

        Totals plus(Totals other) {
            return new Totals(files + other.files, bytes + other.bytes, skippedLinks + other.skippedLinks);
        }

        private static Totals of(SourceTree tree) {
            return new Totals(tree.files().size(), tree.manifest().totalSize(), tree.skippedLinks());
        }
    }

    QueueItem item() {
        return item;
    }

    /**
     * Returns the signal that stops the measurement when the item leaves the queue.
     */
    CancellationToken measurement() {
        return measurement;
    }

    Optional<Totals> totals() {
        return Optional.ofNullable(totals);
    }

    Optional<FailureDescription> failure() {
        return Optional.ofNullable(failure);
    }

    /**
     * Returns whether neither totals nor a failure are known yet.
     */
    boolean isMeasuring() {
        return totals == null && failure == null;
    }

    void complete(SourceTree tree) {
        totals = Totals.of(tree);
    }

    void fail(FailureDescription description) {
        failure = description;
    }

    String contentsText() {
        if (isMeasuring()) {
            return "Measuring";
        }

        if (failure != null) {
            return "Unavailable";
        }

        return item.directory() ? DisplayFormat.count(totals.files(), "file") : "File";
    }

    String sizeText() {
        return DisplayFormat.orUnknown(totals(), measured -> DisplayFormat.bytes(measured.bytes()));
    }
}
