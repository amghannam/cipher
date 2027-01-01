package com.cipher.exception;

/**
 * Signals that encrypted contents failed authentication even though the passphrase matched the container.
 *
 * <p>The container was modified, damaged, or truncated after it was created.
 */
public final class ContainerAuthenticationException extends CipherException {

    /**
     * Creates an exception for an authentication failure.
     *
     * @param cause the failure reported by the cryptographic library
     */
    public ContainerAuthenticationException(Throwable cause) {
        super("The container failed its integrity check. It was modified or damaged after it was created.", cause);
    }
}
