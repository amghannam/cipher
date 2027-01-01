package com.cipher.container;

import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.KDF;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.HKDFParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Decrypts a container by following {@code docs/CONTAINER_FORMAT.md} with the Java runtime alone.
 *
 * <p>This shows that the specification is complete and that containers do not depend on a particular library.
 */
class ContainerFormatSpecificationTest {

    private static final int HEADER = 88;
    private static final int SEGMENT = 1 << 20;
    private static final int STREAM_HEADER = 40;
    private static final int TAG = 16;

    @Test
    void containerCanBeDecryptedFromSpecificationAlone() throws IOException, GeneralSecurityException {
        byte[] contents = new byte[2 * SEGMENT + 12_345];
        new Random(1).nextBytes(contents);
        byte[] container = ContainerFixtures.containerWithSingleFile("data.bin", contents);

        ByteBuffer payload = ByteBuffer.wrap(decryptPayload(container));

        assertEquals(1, payload.getInt());
        assertEquals(1, payload.get());
        assertEquals(0, payload.getLong());
        assertEquals(contents.length, payload.getLong());
        byte[] path = new byte[payload.getShort()];
        payload.get(path);
        assertEquals("data.bin", new String(path, StandardCharsets.UTF_8));
        byte[] restored = new byte[payload.remaining()];
        payload.get(restored);
        assertArrayEquals(contents, restored);
    }

    private static byte[] decryptPayload(byte[] container) throws GeneralSecurityException, IOException {
        byte[] header = Arrays.copyOf(container, HEADER);
        byte[] encrypted = Arrays.copyOfRange(container, HEADER, container.length);
        byte[] streamSalt = Arrays.copyOfRange(encrypted, 1, 33);
        byte[] noncePrefix = Arrays.copyOfRange(encrypted, 33, STREAM_HEADER);
        byte[] payloadKey = expand(rootKey(header), "CIPHER v1 payload key".getBytes(StandardCharsets.US_ASCII));
        SecretKeySpec streamKey = new SecretKeySpec(KDF.getInstance("HKDF-SHA256").deriveData(
                HKDFParameterSpec.ofExtract().addIKM(payloadKey).addSalt(streamSalt).thenExpand(header, 32)), "AES");

        ByteArrayOutputStream plaintext = new ByteArrayOutputStream();
        int start = STREAM_HEADER;
        for (int segment = 0; start < encrypted.length; segment++) {
            int end = Math.min((segment + 1) * SEGMENT, encrypted.length);
            byte last = (byte) (end == encrypted.length ? 1 : 0);
            byte[] nonce = ByteBuffer.allocate(12).put(noncePrefix).putInt(segment).put(last).array();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, streamKey, new GCMParameterSpec(TAG * Byte.SIZE, nonce));
            plaintext.write(cipher.doFinal(encrypted, start, end - start));
            start = end;
        }

        return plaintext.toByteArray();
    }

    private static byte[] rootKey(byte[] header) throws GeneralSecurityException {
        int iterations = ByteBuffer.wrap(header).getInt(16);
        byte[] salt = Arrays.copyOfRange(header, 20, 52);
        PBEKeySpec specification = new PBEKeySpec(ContainerFixtures.PASSPHRASE.toCharArray(), salt, iterations, 256);
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(specification).getEncoded();
    }

    private static byte[] expand(byte[] rootKey, byte[] label) throws GeneralSecurityException {
        SecretKeySpec pseudorandomKey = new SecretKeySpec(rootKey, "Generic");
        return KDF.getInstance("HKDF-SHA256").deriveData(HKDFParameterSpec.expandOnly(pseudorandomKey, label, 32));
    }
}
