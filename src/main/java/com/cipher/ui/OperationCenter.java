package com.cipher.ui;

import com.cipher.operation.FailureDescription;
import com.cipher.operation.LeftoverOutput;
import com.cipher.operation.OperationObserver;
import com.cipher.operation.OperationOutcome;
import com.cipher.operation.OperationRunner;
import com.cipher.operation.OperationStatus;
import com.cipher.operation.OperationTask;
import com.cipher.operation.ProgressSnapshot;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.value.ObservableValue;

/**
 * Makes the state of the active operation observable for the whole interface.
 */
public final class OperationCenter {

    private final OperationRunner runner;
    private final Consumer<OperationStatus> outcomeListener;
    private final ReadOnlyObjectWrapper<ActiveOperation> active = new ReadOnlyObjectWrapper<>();
    private Consumer<Optional<LeftoverOutput>> stopListener;

    /**
     * Creates an operation center.
     *
     * @param runner          the runner, whose observer thread must be the JavaFX Application Thread
     * @param outcomeListener the receiver of the final status of every operation, which runs before its observer
     */
    public OperationCenter(OperationRunner runner, Consumer<OperationStatus> outcomeListener) {
        this.runner = runner;
        this.outcomeListener = outcomeListener;
    }

    /**
     * The operation that is currently running.
     *
     * @param task     the operation
     * @param progress the latest progress, or {@code null} before the first report
     */
    public record ActiveOperation(OperationTask<?> task, ProgressSnapshot progress) {
    }

    /**
     * Returns the property that holds the running operation.
     *
     * @return the property, whose value is {@code null} while no operation is running
     */
    public ReadOnlyObjectProperty<ActiveOperation> activeProperty() {
        return active.getReadOnlyProperty();
    }

    /**
     * Returns the property that tells whether an operation is running.
     *
     * @return the property, for input that must not change in the meantime
     */
    public ObservableValue<Boolean> busyProperty() {
        return active.isNotNull();
    }

    /**
     * Returns whether an operation is running.
     *
     * @return {@code true} if no other operation can start
     */
    public boolean isBusy() {
        return active.get() != null;
    }

    /**
     * Starts an operation.
     *
     * @param <T>      the type of the successful result
     * @param task     the operation
     * @param observer the receiver of events
     * @throws IllegalStateException if another operation is running
     */
    public <T extends OperationOutcome> void start(OperationTask<T> task, OperationObserver<T> observer) {
        runner.submit(task, new TrackingObserver<>(task, observer));
        active.set(new ActiveOperation(task, null));
    }

    /**
     * Asks the running operation to stop.
     */
    public void cancel() {
        runner.cancelActive();
    }

    /**
     * Stops the running operation because the application is about to exit. Its outcome is not announced.
     *
     * @param afterwards the action to run once the operation has ended, or at once if none is running. It receives the
     *                   temporary output that could not be deleted
     */
    public void stop(Consumer<Optional<LeftoverOutput>> afterwards) {
        if (!isBusy()) {
            afterwards.accept(Optional.empty());
            return;
        }

        stopListener = afterwards;
        cancel();
    }

    private final class TrackingObserver<T extends OperationOutcome> implements OperationObserver<T> {

        private final OperationTask<T> task;
        private final OperationObserver<T> observer;

        private TrackingObserver(OperationTask<T> task, OperationObserver<T> observer) {
            this.task = task;
            this.observer = observer;
        }

        @Override
        public void onProgress(ProgressSnapshot progress) {
            active.set(new ActiveOperation(task, progress));
            observer.onProgress(progress);
        }

        @Override
        public void onSuccess(T result) {
            finish(OperationStatus.COMPLETED, Optional.empty(), () -> observer.onSuccess(result));
        }

        @Override
        public void onFailure(FailureDescription failure, Optional<LeftoverOutput> leftover) {
            finish(OperationStatus.FAILED, leftover, () -> observer.onFailure(failure, leftover));
        }

        @Override
        public void onCancelled(Optional<LeftoverOutput> leftover) {
            finish(OperationStatus.CANCELLED, leftover, () -> observer.onCancelled(leftover));
        }

        private void finish(OperationStatus outcome, Optional<LeftoverOutput> leftover, Runnable notification) {
            active.set(null);
            if (stopListener == null) {
                outcomeListener.accept(outcome);
                notification.run();
            } else {
                stopListener.accept(leftover);
            }
        }
    }
}
