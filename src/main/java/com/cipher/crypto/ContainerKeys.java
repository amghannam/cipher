package com.cipher.crypto;

import java.security.MessageDigest;
import java.util.Arrays;

/**
 * The secrets derived from a passphrase for a single container.
 *
 * <p>The payload key encrypts the contents. The key commitment is a public value, stored in the container header, that
 * binds the container to one key and reveals whether a passphrase is correct. Closing the keys overwrites the payload
 * key.
 */
public final class ContainerKeys implements AutoCloseable {

    private final byte[] payloadKey;
    private final byte[] commitment;

    /**
     * Creates the key set and takes ownership of both arrays.
     *
     * @param payloadKey the payload encryption key
     * @param commitment the public key commitment
     */
    ContainerKeys(byte[] payloadKey, byte[] commitment) {
        this.payloadKey = payloadKey;
        this.commitment = commitment;
    }

    /**
     * Returns the public value that commits to these keys.
     *
     * @return a copy of the key commitment
     */
    public byte[] commitment() {
        return commitment.clone();
    }

    /**
     * Returns whether these keys belong to a container, using a constant-time comparison.
     *
     * @param expectedCommitment the key commitment stored in the container header
     * @return {@code true} if the commitments are equal
     */
    public boolean matchesCommitment(byte[] expectedCommitment) {
        return MessageDigest.isEqual(commitment, expectedCommitment);
    }

    /**
     * Overwrites the payload key.
     */
    @Override
    public void close() {
        Arrays.fill(payloadKey, (byte) 0);
    }

    /**
     * Returns the live payload key.
     *
     * @return the internal key bytes, which must not be modified or retained
     */
    byte[] payloadKey() {
        return payloadKey;
    }
}
