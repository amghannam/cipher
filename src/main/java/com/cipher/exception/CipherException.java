package com.cipher.exception;

/**
 * Base type for every failure that CIPHER anticipates and can explain to the user.
 */
public abstract class CipherException extends RuntimeException {

    /**
     * Creates an exception with a message that is safe to log and display.
     *
     * @param message the description of the failure, free of sensitive values
     */
    protected CipherException(String message) {
        super(message);
    }

    /**
     * Creates an exception with a message that is safe to log and display, and the failure that caused it.
     *
     * @param message the description of the failure, free of sensitive values
     * @param cause   the underlying failure, whose own message may contain sensitive values
     */
    protected CipherException(String message, Throwable cause) {
        super(message, cause);
    }
}
