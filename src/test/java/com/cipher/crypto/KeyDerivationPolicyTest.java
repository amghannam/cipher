package com.cipher.crypto;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class KeyDerivationPolicyTest {

    @ParameterizedTest
    @CsvSource({"0, false", "599999, false", "600000, true", "10000000, true", "10000001, false", "4294967295, false"})
    void standardPolicyBoundsIterations(long iterations, boolean accepted) {
        assertEquals(accepted, KeyDerivationPolicy.standard().accepts(iterations));
    }

    @Test
    void unorderedValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new KeyDerivationPolicy(10, 5, 20));
    }
}
