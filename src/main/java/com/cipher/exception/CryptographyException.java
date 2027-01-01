package com.cipher.exception;

/**
 * Signals that the Java runtime could not perform a required cryptographic operation.
 *
 * <p>This indicates an unsuitable runtime environment rather than a problem with a container or passphrase.
 */
public final class CryptographyException extends CipherException {

    /**
     * Creates an exception for an unavailable or failing cryptographic operation.
     *
     * @param cause the failure reported by the cryptographic provider
     */
    public CryptographyException(Throwable cause) {
        super("A required cryptographic operation is not available on this system.", cause);
    }
}
