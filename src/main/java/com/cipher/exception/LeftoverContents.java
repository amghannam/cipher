package com.cipher.exception;

/**
 * What temporary output can contain if it could not be deleted.
 */
public enum LeftoverContents {

    /**
     * Part of a container, which reveals nothing without the passphrase.
     */
    ENCRYPTED,

    /**
     * Restored files, which are readable without the passphrase.
     */
    DECRYPTED
}
