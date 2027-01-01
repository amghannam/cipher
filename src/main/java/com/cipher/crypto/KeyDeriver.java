package com.cipher.crypto;

import com.cipher.exception.CryptographyException;

import javax.crypto.KDF;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.HKDFParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;

/**
 * Derives container keys from a passphrase.
 *
 * <p>PBKDF2-HMAC-SHA256 stretches the passphrase into a 256-bit root key. HKDF-SHA256 then expands the root key into
 * two independent values under distinct labels: the payload key and the key commitment. Instances are stateless and
 * thread-safe.
 */
public final class KeyDeriver {

    /**
     * The length of a derived key and of a key commitment.
     */
    public static final int KEY_LENGTH_BYTES = 32;

    private static final String PASSWORD_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String EXPANSION_ALGORITHM = "HKDF-SHA256";
    private static final byte[] PAYLOAD_KEY_LABEL = "CIPHER v1 payload key".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] COMMITMENT_LABEL = "CIPHER v1 key commitment".getBytes(StandardCharsets.US_ASCII);

    /**
     * Derives the keys for a container. This is deliberately slow.
     *
     * @param passphrase the passphrase, which is neither modified nor retained
     * @param salt       the random salt of the container
     * @param iterations the PBKDF2 iteration count
     * @return the derived keys, which the caller must close
     * @throws CryptographyException if the runtime lacks a required algorithm
     */
    public ContainerKeys derive(Passphrase passphrase, byte[] salt, int iterations) {
        byte[] rootKey = stretch(passphrase, salt, iterations);
        try {
            return new ContainerKeys(expand(rootKey, PAYLOAD_KEY_LABEL), expand(rootKey, COMMITMENT_LABEL));
        } finally {
            Arrays.fill(rootKey, (byte) 0);
        }
    }

    /**
     * Applies PBKDF2-HMAC-SHA256 to a passphrase.
     *
     * @param passphrase the passphrase
     * @param salt       the salt
     * @param iterations the iteration count
     * @return the 256-bit root key
     */
    byte[] stretch(Passphrase passphrase, byte[] salt, int iterations) {
        PBEKeySpec specification =
                new PBEKeySpec(passphrase.characters(), salt, iterations, KEY_LENGTH_BYTES * Byte.SIZE);
        try {
            return SecretKeyFactory.getInstance(PASSWORD_ALGORITHM).generateSecret(specification).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new CryptographyException(e);
        } finally {
            specification.clearPassword();
        }
    }

    private static byte[] expand(byte[] rootKey, byte[] label) {
        SecretKeySpec pseudorandomKey = new SecretKeySpec(rootKey, "Generic");
        try {
            return KDF.getInstance(EXPANSION_ALGORITHM)
                    .deriveData(HKDFParameterSpec.expandOnly(pseudorandomKey, label, KEY_LENGTH_BYTES));
        } catch (GeneralSecurityException e) {
            throw new CryptographyException(e);
        }
    }
}
