package com.cipher.container;

import com.cipher.crypto.KeyDerivationPolicy;
import com.cipher.crypto.KeyDeriver;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.zip.CRC32;

/**
 * Converts container headers to and from their binary form.
 *
 * <p>Every byte of an accepted header is either a fixed value or a field of {@link ContainerHeader}, so encoding a
 * decoded header reproduces the original bytes exactly.
 */
final class ContainerHeaderCodec {

    /**
     * The length of a version 1 header.
     */
    static final int HEADER_LENGTH_BYTES = 88;

    /**
     * The length of the key derivation salt.
     */
    static final int SALT_LENGTH_BYTES = 32;

    /**
     * The leading bytes of every container. The non-ASCII first byte and the line endings expose files that were
     * damaged by text-mode transfers.
     */
    private static final byte[] SIGNATURE = {(byte) 0x89, 'C', 'P', 'H', '\r', '\n', 0x1A, '\n'};

    /**
     * The signature, version, and header length, whose positions are the same in every format version.
     */
    private static final int PREAMBLE_LENGTH_BYTES = SIGNATURE.length + 2 * Short.BYTES;

    private static final int CHECKSUM_OFFSET = HEADER_LENGTH_BYTES - Integer.BYTES;

    private final KeyDerivationPolicy policy;

    /**
     * Creates a codec.
     *
     * @param policy the iteration counts to accept
     */
    ContainerHeaderCodec(KeyDerivationPolicy policy) {
        this.policy = policy;
    }

    /**
     * Encodes a header.
     *
     * @param header the header
     * @return the binary form, which is also the associated data of the payload
     */
    byte[] encode(ContainerHeader header) {
        ByteBuffer buffer = ByteBuffer.allocate(HEADER_LENGTH_BYTES)
                .put(SIGNATURE)
                .putShort((short) header.version())
                .putShort((short) HEADER_LENGTH_BYTES)
                .putShort((short) header.encryptionSuite().identifier())
                .putShort((short) header.keyDerivationAlgorithm().identifier())
                .putInt(header.iterations())
                .put(header.salt())
                .put(header.keyCommitment());
        return buffer.putInt(checksum(buffer.array())).array();
    }

    /**
     * Reads and validates a header.
     *
     * @param input the stream, positioned at the start of a container
     * @return the header
     * @throws ContainerFormatException if the header is invalid or unsupported
     * @throws IOException              if the stream fails
     */
    ContainerHeader read(InputStream input) throws IOException {
        byte[] encoded = Arrays.copyOf(readPreamble(input), HEADER_LENGTH_BYTES);
        int remaining = HEADER_LENGTH_BYTES - PREAMBLE_LENGTH_BYTES;

        if (input.readNBytes(encoded, PREAMBLE_LENGTH_BYTES, remaining) < remaining) {
            throw new ContainerFormatException(ContainerProblem.TRUNCATED);
        }

        if (ByteBuffer.wrap(encoded).getInt(CHECKSUM_OFFSET) != checksum(encoded)) {
            throw new ContainerFormatException(ContainerProblem.MALFORMED);
        }

        return decodeFields(ByteBuffer.wrap(encoded).position(PREAMBLE_LENGTH_BYTES));
    }

    private static byte[] readPreamble(InputStream input) throws IOException {
        byte[] preamble = input.readNBytes(PREAMBLE_LENGTH_BYTES);

        if (!Arrays.equals(Arrays.copyOf(preamble, SIGNATURE.length), SIGNATURE)) {
            throw new ContainerFormatException(ContainerProblem.NOT_A_CONTAINER);
        }

        if (preamble.length < PREAMBLE_LENGTH_BYTES) {
            throw new ContainerFormatException(ContainerProblem.TRUNCATED);
        }

        requireSupportedVersion(ByteBuffer.wrap(preamble).position(SIGNATURE.length));
        return preamble;
    }

    private static void requireSupportedVersion(ByteBuffer fields) {
        if (Short.toUnsignedInt(fields.getShort()) != ContainerHeader.CURRENT_VERSION) {
            throw new ContainerFormatException(ContainerProblem.UNSUPPORTED_VERSION);
        }

        if (Short.toUnsignedInt(fields.getShort()) != HEADER_LENGTH_BYTES) {
            throw new ContainerFormatException(ContainerProblem.MALFORMED);
        }
    }

    private ContainerHeader decodeFields(ByteBuffer fields) {
        EncryptionSuite.fromIdentifier(Short.toUnsignedInt(fields.getShort()));
        KeyDerivationAlgorithm.fromIdentifier(Short.toUnsignedInt(fields.getShort()));
        long iterations = Integer.toUnsignedLong(fields.getInt());

        if (!policy.accepts(iterations)) {
            throw new ContainerFormatException(ContainerProblem.UNSUPPORTED_ALGORITHM);
        }

        byte[] salt = new byte[SALT_LENGTH_BYTES];
        byte[] keyCommitment = new byte[KeyDeriver.KEY_LENGTH_BYTES];
        fields.get(salt).get(keyCommitment);
        return new ContainerHeader((int) iterations, salt, keyCommitment);
    }

    private static int checksum(byte[] encodedHeader) {
        CRC32 checksum = new CRC32();
        checksum.update(encodedHeader, 0, CHECKSUM_OFFSET);
        return (int) checksum.getValue();
    }
}
