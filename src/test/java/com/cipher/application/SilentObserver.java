package com.cipher.application;

import com.cipher.operation.FailureDescription;
import com.cipher.operation.LeftoverOutput;
import com.cipher.operation.OperationObserver;
import com.cipher.operation.ProgressSnapshot;
import java.util.Optional;

/**
 * Ignores all events, for tests that observe the interface instead.
 *
 * @param <T> the type of the successful result
 */
final class SilentObserver<T> implements OperationObserver<T> {

    @Override
    public void onProgress(ProgressSnapshot progress) {
        // The test observes the interface instead.
    }

    @Override
    public void onSuccess(T result) {
        // The test observes the interface instead.
    }

    @Override
    public void onFailure(FailureDescription failure, Optional<LeftoverOutput> leftover) {
        // The test observes the interface instead.
    }

    @Override
    public void onCancelled(Optional<LeftoverOutput> leftover) {
        // The test observes the interface instead.
    }
}
