package com.cipher.container;

/**
 * The public, unencrypted parameters of a container.
 *
 * <p>Nothing in a header is secret, and nothing in a header is trustworthy until the payload has authenticated, because
 * the encoded header is the associated data of the payload encryption. Instances are immutable.
 */
public final class ContainerHeader {

    /**
     * The format version that this release writes and reads.
     */
    public static final int CURRENT_VERSION = 1;

    private final int iterations;
    private final byte[] salt;
    private final byte[] keyCommitment;

    /**
     * Creates a header of the current version.
     *
     * @param iterations    the PBKDF2 iteration count
     * @param salt          the key derivation salt
     * @param keyCommitment the public commitment to the container keys
     */
    ContainerHeader(int iterations, byte[] salt, byte[] keyCommitment) {
        this.iterations = iterations;
        this.salt = salt.clone();
        this.keyCommitment = keyCommitment.clone();
    }

    /**
     * Returns the container format version.
     *
     * @return the version number
     */
    public int version() {
        return CURRENT_VERSION;
    }

    /**
     * Returns the payload encryption construction.
     *
     * @return the encryption suite
     */
    public EncryptionSuite encryptionSuite() {
        return EncryptionSuite.AES_256_GCM_HKDF_STREAMING;
    }

    /**
     * Returns the key derivation algorithm.
     *
     * @return the algorithm
     */
    public KeyDerivationAlgorithm keyDerivationAlgorithm() {
        return KeyDerivationAlgorithm.PBKDF2_HMAC_SHA256;
    }

    /**
     * Returns the key derivation iteration count.
     *
     * @return the number of PBKDF2 iterations
     */
    public int iterations() {
        return iterations;
    }

    /**
     * Returns the key derivation salt.
     *
     * @return a copy of the salt
     */
    public byte[] salt() {
        return salt.clone();
    }

    /**
     * Returns the public commitment to the container keys.
     *
     * @return a copy of the key commitment
     */
    public byte[] keyCommitment() {
        return keyCommitment.clone();
    }
}
