package com.cipher.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;

class PathTextTest {

    @TempDir
    private Path directory;

    @Test
    void textWithoutPathIsRecognized() {
        assertEquals(Optional.empty(), PathText.parse("\0"));
        assertEquals(Optional.of(directory), PathText.parse(directory.toString()));
    }

    @Test
    void surroundingSpacesAreIgnored() {
        assertEquals(Optional.of(directory), PathText.existingDirectory(" " + directory + " "));
    }

    @Test
    void surroundingQuotationMarksAreIgnored() {
        assertEquals(Optional.of(directory), PathText.existingDirectory(" \"" + directory + "\" "));
        assertEquals(Optional.empty(), PathText.fullPath("\"src\""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\0", "src", "\"", "\"\""})
    void incompletePathIsNoDirectory(String text) {
        assertEquals(Optional.empty(), PathText.existingDirectory(text));
    }

    @Test
    void fileAndMissingPathAreNoDirectories() throws Exception {
        var file = Files.createFile(directory.resolve("file"));

        assertEquals(Optional.empty(), PathText.existingDirectory(file.toString()));
        assertEquals(Optional.empty(), PathText.existingDirectory(directory.resolve("missing").toString()));
    }
}
