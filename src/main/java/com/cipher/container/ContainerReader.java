package com.cipher.container;

import com.cipher.exception.ContainerAuthenticationException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Reads the encrypted payload of one container.
 *
 * <p>The caller reads the contents of every file from {@link #contents()} in manifest order and then calls
 * {@link #verifyEnd()}. Until that call returns, truncation may still be undetected and the contents must not be
 * presented as valid.
 */
public final class ContainerReader {

    /**
     * The number of payload bytes that are buffered while reading or writing.
     */
    static final int BUFFER_LENGTH_BYTES = 1 << 16;

    private final InputStream payload;
    private final Manifest manifest;

    /**
     * Creates a reader and reads the manifest.
     *
     * @param decryptingStream the authenticated payload stream
     * @param payloadLength    the number of plaintext bytes that the payload holds
     * @throws ContainerFormatException if the manifest is invalid or does not account for the whole payload
     * @throws IOException              if the source fails
     */
    ContainerReader(InputStream decryptingStream, long payloadLength) throws IOException {
        this.payload = new BufferedInputStream(decryptingStream, BUFFER_LENGTH_BYTES);
        this.manifest = ManifestCodec.read(new DataInputStream(payload));

        requireMatchingLength(payloadLength - ManifestCodec.encodedLength(manifest), manifest.totalSize());
    }

    /**
     * Returns the manifest.
     *
     * @return the authenticated manifest
     */
    public Manifest manifest() {
        return manifest;
    }

    /**
     * Returns the stream that supplies file contents in manifest order.
     *
     * @return the content stream
     */
    public InputStream contents() {
        return payload;
    }

    /**
     * Confirms that the payload ends where the manifest says it does and that its final segment is authentic.
     *
     * @throws ContainerAuthenticationException if the payload was truncated or modified
     * @throws ContainerFormatException         if data follows the last file
     * @throws IOException                      if the source fails
     */
    public void verifyEnd() throws IOException {
        if (payload.read() >= 0) {
            throw new ContainerFormatException(ContainerProblem.MALFORMED);
        }
    }

    private static void requireMatchingLength(long available, long declared) {
        if (available < declared) {
            throw new ContainerFormatException(ContainerProblem.TRUNCATED);
        }

        if (available > declared) {
            throw new ContainerFormatException(ContainerProblem.MALFORMED);
        }
    }
}
