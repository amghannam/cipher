package com.cipher.container;

import com.cipher.crypto.ContainerKeys;
import com.cipher.crypto.KeyDerivationPolicy;
import com.cipher.crypto.KeyDeriver;
import com.cipher.crypto.Passphrase;
import com.cipher.crypto.PayloadCipher;
import com.cipher.exception.ContainerAuthenticationException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import com.cipher.exception.IncorrectPassphraseException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.SecureRandom;

/**
 * Creates and opens containers by combining the header, the derived keys, and the encrypted payload.
 *
 * <p>This is the entry point to the container format. Instances are thread-safe.
 */
public final class ContainerEngine {

    /**
     * The filename extension of containers, including the leading dot.
     */
    public static final String FILE_EXTENSION = ".cph";

    private final KeyDerivationPolicy policy;
    private final ContainerHeaderCodec headerCodec;
    private final KeyDeriver keyDeriver = new KeyDeriver();
    private final SecureRandom random = new SecureRandom();

    /**
     * Creates an engine.
     *
     * @param policy the key derivation cost for new containers and the accepted range for existing ones
     */
    public ContainerEngine(KeyDerivationPolicy policy) {
        this.policy = policy;
        this.headerCodec = new ContainerHeaderCodec(policy);
    }

    /**
     * Calculates the size of the container that results from a manifest.
     *
     * @param manifest the manifest
     * @return the container size in bytes
     */
    public static long containerLength(Manifest manifest) {
        long payloadLength = ManifestCodec.encodedLength(manifest) + manifest.totalSize();
        return ContainerHeaderCodec.HEADER_LENGTH_BYTES + PayloadCipher.ciphertextLength(payloadLength);
    }

    /**
     * Starts a new container with a fresh random salt.
     *
     * @param output     the destination, which the caller keeps responsibility for closing
     * @param passphrase the passphrase, which the caller keeps responsibility for clearing
     * @param manifest   the description of the contents that will follow
     * @return the writer for the contents
     * @throws IOException if the destination fails
     */
    public ContainerWriter create(OutputStream output, Passphrase passphrase, Manifest manifest) throws IOException {
        byte[] salt = new byte[ContainerHeaderCodec.SALT_LENGTH_BYTES];
        random.nextBytes(salt);

        try (ContainerKeys keys = keyDeriver.derive(passphrase, salt, policy.preferredIterations())) {
            ContainerHeader header = new ContainerHeader(policy.preferredIterations(), salt, keys.commitment());
            byte[] encodedHeader = headerCodec.encode(header);
            output.write(encodedHeader);
            OutputStream payload = new PayloadCipher(keys).encryptTo(new UnclosedOutputStream(output), encodedHeader);
            return new ContainerWriter(payload, manifest);
        }
    }

    /**
     * Validates the public structure of a container without using a passphrase.
     *
     * <p>A successful result means that the container is well formed. It does not show that the container is authentic.
     *
     * @param input           the stream, positioned at the start of the container
     * @param containerLength the length of the whole container in bytes
     * @return the public header
     * @throws ContainerFormatException if the structure is invalid or unsupported
     * @throws IOException              if the source fails
     */
    public ContainerHeader readHeader(InputStream input, long containerLength) throws IOException {
        ContainerHeader header = headerCodec.read(input);

        if (!PayloadCipher.isPossibleCiphertextLength(containerLength - ContainerHeaderCodec.HEADER_LENGTH_BYTES)) {
            throw new ContainerFormatException(ContainerProblem.TRUNCATED);
        }

        return header;
    }

    /**
     * Opens the encrypted payload of a container whose header was already read.
     *
     * @param header     the header returned by {@link #readHeader(InputStream, long)}
     * @param passphrase the passphrase, which the caller keeps responsibility for clearing
     * @param payload    the encrypted payload and its length
     * @return the reader for the manifest and contents
     * @throws IncorrectPassphraseException     if the passphrase does not match the container
     * @throws ContainerAuthenticationException if the header or the start of the payload was modified
     * @throws ContainerFormatException         if the manifest is invalid
     * @throws IOException                      if the source fails
     */
    public ContainerReader open(ContainerHeader header, Passphrase passphrase, EncryptedPayload payload)
            throws IOException {
        try (ContainerKeys keys = keyDeriver.derive(passphrase, header.salt(), header.iterations())) {
            if (!keys.matchesCommitment(header.keyCommitment())) {
                throw new IncorrectPassphraseException();
            }

            byte[] encodedHeader = headerCodec.encode(header);
            InputStream decrypted = new PayloadCipher(keys).decryptFrom(payload.stream(), encodedHeader);
            return new ContainerReader(decrypted, PayloadCipher.plaintextLength(payload.length()));
        }
    }
}
