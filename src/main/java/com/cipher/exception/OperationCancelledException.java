package com.cipher.exception;

/**
 * Signals that an operation stopped because the user asked for its cancellation.
 */
public final class OperationCancelledException extends CipherException {

    /**
     * Creates an exception for a cancelled operation.
     */
    public OperationCancelledException() {
        super("The operation was cancelled.");
    }
}
