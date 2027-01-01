package com.cipher.container;

import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;

import java.util.Arrays;

/**
 * The payload encryption constructions that a container can declare.
 *
 * <p>Identifiers are part of the format and must never be reassigned.
 */
public enum EncryptionSuite {

    /**
     * AES-256-GCM in Tink's HKDF-based streaming construction with segments of one mebibyte.
     */
    AES_256_GCM_HKDF_STREAMING(1, "AES-256-GCM");

    private final int identifier;
    private final String displayName;

    EncryptionSuite(int identifier, String displayName) {
        this.identifier = identifier;
        this.displayName = displayName;
    }

    /**
     * Returns the name to present to users.
     *
     * @return the algorithm name
     */
    public String displayName() {
        return displayName;
    }

    /**
     * Returns the value that represents this suite in a container header.
     *
     * @return the format identifier
     */
    int identifier() {
        return identifier;
    }

    /**
     * Finds the suite for a value read from a container header.
     *
     * @param identifier the declared identifier
     * @return the matching suite
     * @throws ContainerFormatException if the identifier is unknown
     */
    static EncryptionSuite fromIdentifier(int identifier) {
        return Arrays.stream(values())
                .filter(suite -> suite.identifier == identifier)
                .findFirst()
                .orElseThrow(() -> new ContainerFormatException(ContainerProblem.UNSUPPORTED_ALGORITHM));
    }
}
