package com.cipher.container;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Writes the encrypted payload of one container.
 *
 * <p>After creation, the caller writes the contents of every file to {@link #contents()} in manifest order and then
 * calls {@link #finish()}. A writer that is abandoned without finishing leaves output that readers reject as
 * incomplete. The writer never closes the underlying stream, which remains the responsibility of the caller.
 */
public final class ContainerWriter {

    private static final int BUFFER_LENGTH_BYTES = 1 << 16;

    private final OutputStream payload;

    /**
     * Creates a writer and writes the manifest.
     *
     * @param encryptingStream the payload encryption stream, whose closure completes the payload
     * @param manifest         the manifest
     * @throws IOException if the destination fails
     */
    ContainerWriter(OutputStream encryptingStream, Manifest manifest) throws IOException {
        this.payload = new BufferedOutputStream(encryptingStream, BUFFER_LENGTH_BYTES);
        ManifestCodec.write(manifest, new DataOutputStream(payload));
    }

    /**
     * Returns the stream that receives file contents. The caller must not close it.
     *
     * @return the content stream
     */
    public OutputStream contents() {
        return payload;
    }

    /**
     * Writes the final authenticated segment, which marks the container as complete.
     *
     * @throws IOException if the destination fails
     */
    public void finish() throws IOException {
        payload.close();
    }
}
