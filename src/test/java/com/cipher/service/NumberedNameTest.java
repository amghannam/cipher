package com.cipher.service;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NumberedNameTest {

    @Test
    void availableNameIsUnchanged() {
        assertEquals("a.txt", NumberedName.forFile("a.txt", _ -> false));
    }

    @Test
    void fileNumberPrecedesExtension() {
        assertEquals("a (3).txt", NumberedName.forFile("a.txt", Set.of("a.txt", "a (2).txt")::contains));
        assertEquals(".profile (2)", NumberedName.forFile(".profile", Set.of(".profile")::contains));
    }

    @Test
    void directoryNumberFollowsWholeName() {
        assertEquals("v1.0 (2)", NumberedName.forDirectory("v1.0", Set.of("v1.0")::contains));
    }
}
