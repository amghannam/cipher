package com.cipher.crypto;

import com.cipher.exception.ContainerAuthenticationException;
import com.cipher.exception.CryptographyException;
import com.google.crypto.tink.InsecureSecretKeyAccess;
import com.google.crypto.tink.StreamingAead;
import com.google.crypto.tink.streamingaead.AesGcmHkdfStreamingKey;
import com.google.crypto.tink.streamingaead.AesGcmHkdfStreamingParameters;
import com.google.crypto.tink.streamingaead.AesGcmHkdfStreamingParameters.HashType;
import com.google.crypto.tink.subtle.AesGcmHkdfStreaming;
import com.google.crypto.tink.util.SecretBytes;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.GeneralSecurityException;

/**
 * Encrypts and decrypts payloads of any size with Tink's AES-256-GCM-HKDF streaming construction.
 *
 * <p>The payload is divided into one-mebibyte segments. Each segment is authenticated together with its position and
 * with whether it is the last one, so modified, reordered, removed, and truncated segments are all detected. Plaintext
 * is released only after the segment that contains it authenticates, and memory use is bounded by the segment size.
 */
public final class PayloadCipher {

    private static final int SEGMENT_LENGTH_BYTES = 1 << 20;
    private static final int STREAM_HEADER_LENGTH_BYTES = 40;
    private static final int TAG_LENGTH_BYTES = 16;

    private final StreamingAead streamingAead;

    /**
     * Creates a cipher for one container.
     *
     * @param keys the container keys, which can be closed as soon as the cipher exists
     * @throws CryptographyException if the runtime cannot provide AES-256-GCM
     */
    public PayloadCipher(ContainerKeys keys) {
        try {
            AesGcmHkdfStreamingParameters parameters = AesGcmHkdfStreamingParameters.builder()
                    .setKeySizeBytes(KeyDeriver.KEY_LENGTH_BYTES)
                    .setDerivedAesGcmKeySizeBytes(KeyDeriver.KEY_LENGTH_BYTES)
                    .setHkdfHashType(HashType.SHA256)
                    .setCiphertextSegmentSizeBytes(SEGMENT_LENGTH_BYTES)
                    .build();
            SecretBytes keyMaterial = SecretBytes.copyFrom(keys.payloadKey(), InsecureSecretKeyAccess.get());
            streamingAead = AesGcmHkdfStreaming.create(AesGcmHkdfStreamingKey.create(parameters, keyMaterial));
        } catch (GeneralSecurityException e) {
            throw new CryptographyException(e);
        }
    }

    /**
     * Returns whether a payload of the given length could have been produced by this construction.
     *
     * @param ciphertextLength the length of the encrypted payload in bytes
     * @return {@code true} if the length is structurally possible
     */
    public static boolean isPossibleCiphertextLength(long ciphertextLength) {
        long trailingLength = ciphertextLength % SEGMENT_LENGTH_BYTES;

        if (ciphertextLength < SEGMENT_LENGTH_BYTES) {
            return ciphertextLength >= STREAM_HEADER_LENGTH_BYTES + TAG_LENGTH_BYTES;
        }

        return trailingLength == 0 || trailingLength > TAG_LENGTH_BYTES;
    }

    /**
     * Calculates how many plaintext bytes an encrypted payload holds.
     *
     * @param ciphertextLength a length accepted by {@link #isPossibleCiphertextLength(long)}
     * @return the plaintext length in bytes
     */
    public static long plaintextLength(long ciphertextLength) {
        long segments = Math.ceilDiv(ciphertextLength, SEGMENT_LENGTH_BYTES);
        return ciphertextLength - STREAM_HEADER_LENGTH_BYTES - segments * TAG_LENGTH_BYTES;
    }

    /**
     * Calculates how many bytes the encrypted form of a payload occupies.
     *
     * @param plaintextLength the plaintext length in bytes
     * @return the encrypted length in bytes
     */
    public static long ciphertextLength(long plaintextLength) {
        long plaintextPerSegment = SEGMENT_LENGTH_BYTES - TAG_LENGTH_BYTES;
        long segments = Math.max(1, Math.ceilDiv(plaintextLength + STREAM_HEADER_LENGTH_BYTES, plaintextPerSegment));
        return plaintextLength + STREAM_HEADER_LENGTH_BYTES + segments * TAG_LENGTH_BYTES;
    }

    /**
     * Wraps a stream so that everything written to it is encrypted.
     *
     * <p>Closing the returned stream writes the final segment and thereby declares the payload complete. A caller that
     * abandons an operation must not close it, and must discard what was written instead.
     *
     * @param ciphertext     the stream that receives the encrypted payload
     * @param associatedData the public data to authenticate together with the payload
     * @return the encrypting stream
     * @throws IOException if the underlying stream fails
     */
    public OutputStream encryptTo(OutputStream ciphertext, byte[] associatedData) throws IOException {
        try {
            return streamingAead.newEncryptingStream(ciphertext, associatedData);
        } catch (GeneralSecurityException e) {
            throw new CryptographyException(e);
        }
    }

    /**
     * Wraps a stream so that everything read from it is decrypted and authenticated.
     *
     * <p>The payload as a whole is authentic only after the returned stream reports its end. Authentication failures
     * surface as {@link ContainerAuthenticationException}.
     *
     * @param ciphertext     the stream that supplies the encrypted payload
     * @param associatedData the public data that was authenticated together with the payload
     * @return the decrypting stream
     * @throws IOException if the underlying stream fails
     */
    public InputStream decryptFrom(InputStream ciphertext, byte[] associatedData) throws IOException {
        try {
            return new AuthenticatingInputStream(streamingAead.newDecryptingStream(ciphertext, associatedData));
        } catch (GeneralSecurityException e) {
            throw new CryptographyException(e);
        }
    }
}
