package com.cipher.ui;

import com.cipher.operation.FailureDescription;
import com.cipher.operation.LeftoverOutput;
import com.cipher.operation.OperationObserver;
import com.cipher.operation.ProgressSnapshot;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Forwards the events of an operation to an {@link OperationPane}.
 *
 * @param <T>            the type of the successful result
 * @param pane           the pane that shows progress and failures
 * @param successHandler the presentation of a successful result
 * @param failureHandler the presentation of a failure outside the pane
 */
record PaneObserver<T>(OperationPane pane, Consumer<T> successHandler, Consumer<FailureDescription> failureHandler)
        implements OperationObserver<T> {

    /**
     * Creates an observer for an operation whose failures appear only in the pane.
     *
     * @param pane           the pane that shows progress and failures
     * @param successHandler the presentation of a successful result
     */
    PaneObserver(OperationPane pane, Consumer<T> successHandler) {
        this(pane, successHandler, _ -> {
        });
    }

    @Override
    public void onProgress(ProgressSnapshot progress) {
        pane.showProgress(progress);
    }

    @Override
    public void onSuccess(T result) {
        successHandler.accept(result);
    }

    @Override
    public void onFailure(FailureDescription failure, Optional<LeftoverOutput> leftover) {
        pane.showFailure(failure);
        leftover.ifPresent(pane::showLeftover);
        failureHandler.accept(failure);
    }

    @Override
    public void onCancelled(Optional<LeftoverOutput> leftover) {
        pane.showCancelled();
        leftover.ifPresent(pane::showLeftover);
    }
}
