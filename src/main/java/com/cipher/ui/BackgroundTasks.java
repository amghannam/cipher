package com.cipher.ui;

import com.cipher.operation.FailureDescription;
import com.cipher.operation.FailureTrace;
import javafx.application.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Keeps short filesystem queries away from the JavaFX Application Thread.
 *
 * <p>These queries are not operations: they have no progress and do not appear in the activity history.
 */
final class BackgroundTasks {

    private static final Logger LOGGER = LoggerFactory.getLogger(BackgroundTasks.class);

    private BackgroundTasks() {
        // Prevents instantiation because tasks share no state.
    }

    /**
     * Runs a query on a background thread and delivers its outcome on the JavaFX Application Thread.
     *
     * @param <T>       the type of the result
     * @param query     the query
     * @param onSuccess the receiver of the result
     * @param onFailure the receiver of a failure
     */
    static <T> void run(Callable<T> query, Consumer<T> onSuccess, Consumer<FailureDescription> onFailure) {
        Thread.ofVirtual().name("cipher-query").start(() -> {
            try {
                T result = query.call();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (Exception e) {
                LOGGER.debug("A background query failed: {}", FailureTrace.of(e));
                FailureDescription failure = FailureDescription.of(e);
                Platform.runLater(() -> onFailure.accept(failure));
            }
        });
    }
}
