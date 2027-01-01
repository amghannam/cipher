package com.cipher.operation;

import com.cipher.exception.OperationCancelledException;

/**
 * A one-way signal that asks an operation to stop at its next safe point.
 *
 * <p>Any thread can request cancellation. The operation decides when to honor the request by calling
 * {@link #throwIfCancelled()}.
 */
public final class CancellationToken {

    private volatile boolean cancelled;

    /**
     * Requests cancellation. Repeated requests have no further effect.
     */
    public void cancel() {
        cancelled = true;
    }

    /**
     * Stops the calling operation if cancellation was requested.
     *
     * @throws OperationCancelledException if cancellation was requested
     */
    public void throwIfCancelled() {
        if (cancelled) {
            throw new OperationCancelledException();
        }
    }
}
