package com.cipher.crypto;

import com.cipher.exception.ContainerAuthenticationException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayloadCipherTest {

    private static final int SEGMENT = 1 << 20;
    private static final int FIRST_SEGMENT_CAPACITY = SEGMENT - 40 - 16;
    private static final byte[] ASSOCIATED_DATA = {1, 2, 3};

    private final PayloadCipher cipher = new PayloadCipher(new ContainerKeys(new byte[32], new byte[32]));

    @ParameterizedTest
    @ValueSource(ints = {0, 1, FIRST_SEGMENT_CAPACITY - 1, FIRST_SEGMENT_CAPACITY, FIRST_SEGMENT_CAPACITY + 1,
            FIRST_SEGMENT_CAPACITY + SEGMENT - 16, 3 * SEGMENT})
    void roundTripPreservesDataAndLengthFormulas(int length) throws IOException {
        byte[] plaintext = randomBytes(length);

        byte[] ciphertext = encrypt(plaintext);

        assertArrayEquals(plaintext, decrypt(ciphertext, ASSOCIATED_DATA));
        assertEquals(ciphertext.length, PayloadCipher.ciphertextLength(length));
        assertEquals(length, PayloadCipher.plaintextLength(ciphertext.length));
        assertTrue(PayloadCipher.isPossibleCiphertextLength(ciphertext.length));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 32, 33, 39, 40, 500, SEGMENT - 1, SEGMENT, SEGMENT + 20})
    void modifiedByteIsDetected(int position) throws IOException {
        byte[] ciphertext = encrypt(randomBytes(SEGMENT + 100));
        ciphertext[position] ^= 1;

        assertThrows(ContainerAuthenticationException.class, () -> decrypt(ciphertext, ASSOCIATED_DATA));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 17, 100, SEGMENT, 2 * SEGMENT})
    void truncationIsDetected(int removedBytes) throws IOException {
        byte[] ciphertext = encrypt(randomBytes(3 * SEGMENT));
        byte[] truncated = Arrays.copyOf(ciphertext, ciphertext.length - removedBytes);

        assertThrows(ContainerAuthenticationException.class, () -> decrypt(truncated, ASSOCIATED_DATA));
    }

    @Test
    void exchangedSegmentsAreDetected() throws IOException {
        byte[] ciphertext = encrypt(randomBytes(4 * SEGMENT));
        byte[] exchanged = ciphertext.clone();
        System.arraycopy(ciphertext, SEGMENT, exchanged, 2 * SEGMENT, SEGMENT);
        System.arraycopy(ciphertext, 2 * SEGMENT, exchanged, SEGMENT, SEGMENT);

        assertThrows(ContainerAuthenticationException.class, () -> decrypt(exchanged, ASSOCIATED_DATA));
    }

    @Test
    void differentAssociatedDataIsDetected() throws IOException {
        byte[] ciphertext = encrypt(randomBytes(10));

        assertThrows(ContainerAuthenticationException.class, () -> decrypt(ciphertext, new byte[]{1, 2, 4}));
    }

    @Test
    void repeatedEncryptionUsesFreshStreamSaltAndNonce() throws IOException {
        byte[] plaintext = randomBytes(10);

        String first = HexFormat.of().formatHex(encrypt(plaintext), 1, 40);
        String second = HexFormat.of().formatHex(encrypt(plaintext), 1, 40);

        assertNotEquals(first, second);
    }

    @ParameterizedTest
    @ValueSource(longs = {-88, 0, 55, SEGMENT + 1, SEGMENT + 16})
    void impossibleLengthsAreRecognized(long length) {
        assertFalse(PayloadCipher.isPossibleCiphertextLength(length));
    }

    private byte[] encrypt(byte[] plaintext) throws IOException {
        ByteArrayOutputStream ciphertext = new ByteArrayOutputStream();
        try (OutputStream stream = cipher.encryptTo(ciphertext, ASSOCIATED_DATA)) {
            stream.write(plaintext);
        }

        return ciphertext.toByteArray();
    }

    private byte[] decrypt(byte[] ciphertext, byte[] associatedData) throws IOException {
        try (InputStream stream = cipher.decryptFrom(new ByteArrayInputStream(ciphertext), associatedData)) {
            return stream.readAllBytes();
        }
    }

    private static byte[] randomBytes(int length) {
        byte[] bytes = new byte[length];
        new Random(length).nextBytes(bytes);
        return bytes;
    }
}
