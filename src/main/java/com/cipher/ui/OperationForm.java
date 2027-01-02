package com.cipher.ui;

import com.cipher.crypto.Passphrase;
import com.cipher.operation.OperationObserver;
import com.cipher.operation.OperationOutcome;
import com.cipher.operation.OperationTask;
import java.util.Optional;
import java.util.function.Supplier;
import javafx.scene.Node;

/**
 * The behavior that all screens for operations share. An operation can start once nothing blocks it, and its input is
 * disabled while any operation runs.
 */
final class OperationForm {

    private final OperationCenter operations;
    private final View view;
    private final Supplier<Optional<String>> blocker;

    /**
     * Creates the behavior of a screen.
     *
     * @param operations the operations of the session
     * @param view       the parts of the screen
     * @param blocker    the source of the reason why the input is incomplete, which is empty if it is complete
     */
    OperationForm(OperationCenter operations, View view, Supplier<Optional<String>> blocker) {
        this.operations = operations;
        this.view = view;
        this.blocker = blocker;
        view.pane().setOnCancel(operations::cancel);
        view.input().disableProperty().bind(operations.busyProperty());
        operations.activeProperty().subscribe(_ -> refresh());
    }

    /**
     * The parts of a screen for an operation.
     *
     * @param input   the input, including the actions
     * @param actions the buttons that start the operation and reset the input
     * @param pane    the pane that shows progress and results
     */
    record View(Node input, OperationActions actions, OperationPane pane) {
    }

    /**
     * Updates the actions after the input has changed.
     */
    void refresh() {
        view.actions().showBlocker(currentBlocker());
    }

    /**
     * Checks the input once more and then starts. A folder, for example, can disappear after the user selected it.
     *
     * @param start the action, which runs only if nothing blocks the operation and the user has not signed out
     */
    void startIfReady(Runnable start) {
        Optional<String> reason = currentBlocker();
        view.actions().showBlocker(reason);
        if (reason.isEmpty() && !view.input().isDisabled()) {
            start.run();
        }
    }

    /**
     * Starts an operation and clears its passphrase as soon as it has ended.
     *
     * @param <T>        the type of the successful result
     * @param task       the operation
     * @param passphrase the passphrase that the operation uses
     * @param observer   the receiver of events
     */
    <T extends OperationOutcome> void start(
            OperationTask<T> task, Passphrase passphrase, OperationObserver<T> observer) {
        view.pane().begin();
        operations.start(new OperationTask<>(task.type(), monitor -> {
            try (passphrase) {
                return task.work().perform(monitor);
            }
        }), observer);
    }

    private Optional<String> currentBlocker() {
        return operations.isBusy() ? Optional.of("Another operation is running.") : blocker.get();
    }
}
