package com.cipher.operation;

import com.cipher.exception.OperationCancelledException;
import java.time.Clock;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs operations on a dedicated background thread, one at a time, and records them in the activity history.
 *
 * <p>Allowing a single active operation rules out conflicts between operations that use the same output. The public
 * methods must be called on the observer thread, which is also the thread that receives all callbacks.
 */
public final class OperationRunner implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(OperationRunner.class);
    private static final long SHUTDOWN_TIMEOUT_SECONDS = 10;

    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("cipher-operation").factory());
    private final Executor observerThread;
    private final ActivityHistory history;
    private final Clock clock;
    private volatile CancellationToken activeOperation;
    private long nextId = 1;

    /**
     * Creates a runner.
     *
     * @param observerThread the executor that runs callbacks and history updates
     * @param history        the history that receives every operation
     * @param clock          the source of timestamps
     */
    public OperationRunner(Executor observerThread, ActivityHistory history, Clock clock) {
        this.observerThread = observerThread;
        this.history = history;
        this.clock = clock;
    }

    /**
     * Starts an operation.
     *
     * @param <T>      the type of the successful result
     * @param task     the operation
     * @param observer the receiver of events
     * @throws IllegalStateException if another operation is active
     */
    public <T extends OperationOutcome> void submit(OperationTask<T> task, OperationObserver<T> observer) {
        if (isBusy()) {
            throw new IllegalStateException("Another operation is active");
        }

        var cancellation = new CancellationToken();
        activeOperation = cancellation;
        var pending = ActivityRecord.pending(nextId++, task.type(), clock.instant());
        history.store(pending);
        worker.execute(() -> run(task, observer, new Execution(pending, cancellation)));
    }

    /**
     * Returns whether an operation is active.
     *
     * @return {@code true} from submission until the terminal callback is about to be delivered
     */
    public boolean isBusy() {
        return activeOperation != null;
    }

    /**
     * Asks the active operation to stop. The observer is notified once cleanup has finished.
     */
    public void cancelActive() {
        CancellationToken cancellation = activeOperation;
        if (cancellation != null) {
            cancellation.cancel();
        }
    }

    /**
     * Cancels the active operation and waits for a limited time until its cleanup has finished.
     */
    @Override
    public void close() {
        cancelActive();
        worker.shutdown();
        try {
            if (!worker.awaitTermination(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                LOGGER.warn("An operation did not stop in time and may leave temporary files behind");
            }
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
    }

    private <T extends OperationOutcome> void run(
            OperationTask<T> task, OperationObserver<T> observer, Execution execution) {
        ActivityRecord running = execution.pending().started(clock.instant());
        observerThread.execute(() -> history.store(running));
        var monitor = new OperationMonitor(
                execution.cancellation(), progress -> observerThread.execute(() -> observer.onProgress(progress)));
        try {
            T result = task.work().perform(monitor);
            finish(running.completed(clock.instant(), result), () -> observer.onSuccess(result));
        } catch (OperationCancelledException e) {
            var leftover = LeftoverOutput.of(e);
            finish(running.cancelled(clock.instant()), () -> observer.onCancelled(leftover));
        } catch (Throwable e) { // The observer must learn about every failure, including errors.
            var description = FailureDescription.of(e);
            var leftover = LeftoverOutput.of(e);
            finish(running.failed(clock.instant(), description.summary()),
                    () -> observer.onFailure(description, leftover));
            LOGGER.warn("{} failed: {}", task.type(), FailureTrace.of(e));
        }
    }

    private void finish(ActivityRecord record, Runnable notification) {
        LOGGER.info("{} finished with status {} after {} ms",
                record.type(), record.status(), record.duration().toMillis());
        observerThread.execute(() -> {
            activeOperation = null;
            history.store(record);
            notification.run();
        });
    }

    private record Execution(ActivityRecord pending, CancellationToken cancellation) {
    }
}
