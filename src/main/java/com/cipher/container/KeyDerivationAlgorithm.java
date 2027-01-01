package com.cipher.container;

import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;

import java.util.Arrays;

/**
 * The key derivation algorithms that a container can declare.
 *
 * <p>Identifiers are part of the format and must never be reassigned.
 */
public enum KeyDerivationAlgorithm {

    /**
     * PBKDF2 with HMAC-SHA256, followed by HKDF-SHA256 expansion.
     */
    PBKDF2_HMAC_SHA256(1, "PBKDF2-HMAC-SHA256");

    private final int identifier;
    private final String displayName;

    KeyDerivationAlgorithm(int identifier, String displayName) {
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
     * Returns the value that represents this algorithm in a container header.
     *
     * @return the format identifier
     */
    int identifier() {
        return identifier;
    }

    /**
     * Finds the algorithm for a value read from a container header.
     *
     * @param identifier the declared identifier
     * @return the matching algorithm
     * @throws ContainerFormatException if the identifier is unknown
     */
    static KeyDerivationAlgorithm fromIdentifier(int identifier) {
        return Arrays.stream(values())
                .filter(algorithm -> algorithm.identifier == identifier)
                .findFirst()
                .orElseThrow(() -> new ContainerFormatException(ContainerProblem.UNSUPPORTED_ALGORITHM));
    }
}
