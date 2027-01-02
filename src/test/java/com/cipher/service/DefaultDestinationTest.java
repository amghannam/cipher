package com.cipher.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;

class DefaultDestinationTest {

    @TempDir
    private Path directory;

    @Test
    void existingPreferredDirectoryIsUsed() throws Exception {
        Path preferred = Files.createDirectory(directory.resolve("preferred"));

        var destination = DefaultDestination.forSource(preferred.toString(), directory.resolve("source.txt"));

        assertEquals(Optional.of(preferred), destination);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "\0", "src"})
    void unusablePreferenceFallsBackToSourceDirectory(String preferred) {
        var destination = DefaultDestination.forSource(preferred, directory.resolve("source.txt"));

        assertEquals(Optional.of(directory), destination);
    }

    @Test
    void missingPreferredDirectoryFallsBackToSourceDirectory() {
        var missing = directory.resolve("missing").toString();

        assertEquals(Optional.of(directory), DefaultDestination.forSource(missing, directory.resolve("source.txt")));
    }

    @Test
    void driveHasNoDefaultDestination() {
        assertEquals(Optional.empty(), DefaultDestination.forSource("", directory.getRoot()));
    }
}
