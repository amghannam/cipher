package com.cipher.operation;

import java.util.Optional;

/**
 * Receives the events of one operation on the observer thread. Exactly one terminal callback is delivered.
 *
 * @param <T> the type of the successful result
 */
public interface OperationObserver<T> {

    /**
     * Reports progress.
     *
     * @param progress the current state
     */
    void onProgress(ProgressSnapshot progress);

    /**
     * Reports successful completion.
     *
     * @param result the result
     */
    void onSuccess(T result);

    /**
     * Reports a failure.
     *
     * @param failure  the description of the failure
     * @param leftover the temporary output that could not be deleted, or an empty value if nothing remains
     */
    void onFailure(FailureDescription failure, Optional<LeftoverOutput> leftover);

    /**
     * Reports that the operation stopped after a cancellation request.
     *
     * @param leftover the temporary output that could not be deleted, or an empty value if nothing remains
     */
    void onCancelled(Optional<LeftoverOutput> leftover);
}
