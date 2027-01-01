package com.cipher.operation;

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
     * @param failure the description of the failure
     */
    void onFailure(FailureDescription failure);

    /**
     * Reports that the operation stopped after a cancellation request.
     */
    void onCancelled();
}
