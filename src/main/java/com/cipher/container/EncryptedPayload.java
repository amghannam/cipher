package com.cipher.container;

import java.io.InputStream;

/**
 * The encrypted part of a container that follows its header.
 *
 * @param stream the stream, positioned immediately after the header
 * @param length the number of encrypted bytes
 */
public record EncryptedPayload(InputStream stream, long length) {

    /**
     * Describes the payload of a container whose header was already consumed.
     *
     * @param stream          the stream, positioned immediately after the header
     * @param containerLength the length of the whole container in bytes
     * @return the payload
     */
    public static EncryptedPayload following(InputStream stream, long containerLength) {
        return new EncryptedPayload(stream, containerLength - ContainerHeaderCodec.HEADER_LENGTH_BYTES);
    }
}
