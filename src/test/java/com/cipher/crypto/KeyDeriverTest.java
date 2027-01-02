package com.cipher.crypto;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyDeriverTest {

    private static final int FEW_ITERATIONS = 10;
    private static final byte[] SALT = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);

    private final KeyDeriver deriver = new KeyDeriver();
    private final Passphrase passphrase = Passphrase.copyOf("correct horse battery");

    @AfterEach
    void closePassphrase() {
        passphrase.close();
    }

    /**
     * The expected values are the first 32 bytes of the PBKDF2-HMAC-SHA-256 vectors in RFC 7914, section 11.
     */
    @ParameterizedTest
    @CsvSource({
            "passwd, salt, 1, 55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc",
            "Password, NaCl, 80000, 4ddcd8f60b98be21830cee5ef22701f9641a4418d04c0414aeff08876b34ab56"
    })
    void stretchMatchesPublishedVectors(String password, String salt, int iterations, String expected) {
        try (var published = Passphrase.copyOf(password)) {
            byte[] key = deriver.stretch(published, salt.getBytes(StandardCharsets.US_ASCII), iterations);

            assertArrayEquals(HexFormat.of().parseHex(expected), key);
        }
    }

    @Test
    void equalInputsProduceEqualKeys() {
        try (var first = derive(SALT);
             var second = derive(SALT)) {

            assertArrayEquals(first.payloadKey(), second.payloadKey());
            assertTrue(first.matchesCommitment(second.commitment()));
        }
    }

    @Test
    void differentSaltsProduceDifferentKeys() {
        byte[] otherSalt = SALT.clone();
        otherSalt[0]++;

        try (var first = derive(SALT);
             var second = derive(otherSalt)) {

            assertFalse(first.matchesCommitment(second.commitment()));
        }
    }

    @Test
    void commitmentDoesNotRevealPayloadKey() {
        try (var keys = derive(SALT)) {

            assertFalse(keys.matchesCommitment(keys.payloadKey()));
        }
    }

    @Test
    void closingKeysOverwritesPayloadKey() {
        var keys = derive(SALT);

        keys.close();

        assertArrayEquals(new byte[KeyDeriver.KEY_LENGTH_BYTES], keys.payloadKey());
    }

    private ContainerKeys derive(byte[] salt) {
        return deriver.derive(passphrase, salt, FEW_ITERATIONS);
    }
}
