package com.cipher.exception;

/**
 * Signals that a passphrase does not match the key commitment stored in a container.
 */
public final class IncorrectPassphraseException extends CipherException {

    /**
     * Creates an exception for a passphrase mismatch.
     */
    public IncorrectPassphraseException() {
        super("The passphrase does not match this container.");
    }
}
