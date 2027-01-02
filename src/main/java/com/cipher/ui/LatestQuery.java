package com.cipher.ui;

import com.cipher.operation.FailureDescription;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Runs background queries that replace each other. Only the latest one reports its outcome, even if an earlier one
 * takes longer. A query is confined to the JavaFX thread, apart from its work.
 */
final class LatestQuery {

    private Object latest;

    /**
     * Runs a query in the background and discards the outcome of earlier ones.
     *
     * @param <T>       the type of the result
     * @param query     the work to do in the background
     * @param onSuccess the receiver of the result
     * @param onFailure the receiver of a failure
     */
    <T> void run(Callable<T> query, Consumer<T> onSuccess, Consumer<FailureDescription> onFailure) {
        var current = new Object();
        latest = current;
        BackgroundTasks.run(query, unlessReplaced(current, onSuccess), unlessReplaced(current, onFailure));
    }

    /**
     * Discards the outcome of a query that is still running.
     */
    void discard() {
        latest = null;
    }

    private <T> Consumer<T> unlessReplaced(Object query, Consumer<T> receiver) {
        return outcome -> {
            if (query == latest) {
                receiver.accept(outcome);
            }
        };
    }
}
