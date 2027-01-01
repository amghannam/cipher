package com.cipher.crypto;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyDeriverTest {

    private static final int FEW_ITERATIONS = 10;
    private static final byte[] SALT = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);

    private final KeyDeriver deriver = new KeyDeriver();

    /**
     * The expected values are the first 32 bytes of the PBKDF2-HMAC-SHA-256 vectors in RFC 7914, section 11.
     */
    @ParameterizedTest
    @CsvSource({
            "passwd, salt, 1, 55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc",
            "Password, NaCl, 80000, 4ddcd8f60b98be21830cee5ef22701f9641a4418d04c0414aeff08876b34ab56"
    })
    void stretchMatchesPublishedVectors(String password, String salt, int iterations, String expected) {
        try (Passphrase passphrase = Passphrase.copyOf(password)) {
            byte[] key = deriver.stretch(passphrase, salt.getBytes(StandardCharsets.US_ASCII), iterations);

            assertArrayEquals(HexFormat.of().parseHex(expected), key);
        }
    }

    @Test
    void equalInputsProduceEqualKeys() {
        try (Passphrase passphrase = Passphrase.copyOf("correct horse battery");
             ContainerKeys first = deriver.derive(passphrase, SALT, FEW_ITERATIONS);
             ContainerKeys second = deriver.derive(passphrase, SALT, FEW_ITERATIONS)) {

            assertArrayEquals(first.payloadKey(), second.payloadKey());
            assertTrue(first.matchesCommitment(second.commitment()));
        }
    }

    @Test
    void differentSaltsProduceDifferentKeys() {
        byte[] otherSalt = SALT.clone();
        otherSalt[0]++;

        try (Passphrase passphrase = Passphrase.copyOf("correct horse battery");
             ContainerKeys first = deriver.derive(passphrase, SALT, FEW_ITERATIONS);
             ContainerKeys second = deriver.derive(passphrase, otherSalt, FEW_ITERATIONS)) {

            assertFalse(first.matchesCommitment(second.commitment()));
        }
    }

    @Test
    void commitmentDoesNotRevealPayloadKey() {
        try (Passphrase passphrase = Passphrase.copyOf("correct horse battery");
             ContainerKeys keys = deriver.derive(passphrase, SALT, FEW_ITERATIONS)) {

            assertFalse(keys.matchesCommitment(keys.payloadKey()));
        }
    }

    @Test
    void closingKeysOverwritesPayloadKey() {
        try (Passphrase passphrase = Passphrase.copyOf("correct horse battery")) {
            ContainerKeys keys = deriver.derive(passphrase, SALT, FEW_ITERATIONS);

            keys.close();

            assertArrayEquals(new byte[KeyDeriver.KEY_LENGTH_BYTES], keys.payloadKey());
        }
    }
}
