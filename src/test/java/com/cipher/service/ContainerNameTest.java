package com.cipher.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContainerNameTest {

    @TempDir
    private Path directory;

    @Test
    void suggestionFollowsSelection() throws Exception {
        var file = Files.createFile(directory.resolve("Report.final.pdf"));
        var hidden = Files.createFile(directory.resolve(".profile"));
        var folder = Files.createDirectory(directory.resolve("Photos 2.0"));

        assertEquals("", ContainerName.suggestFor(List.of()));
        assertEquals("Report.final", ContainerName.suggestFor(List.of(file)));
        assertEquals(".profile", ContainerName.suggestFor(List.of(hidden)));
        assertEquals("Photos 2.0", ContainerName.suggestFor(List.of(folder)));
        assertEquals("Encrypted files", ContainerName.suggestFor(List.of(file, folder)));
        assertEquals("Backup (2)", ContainerName.suggestFor(List.of(directory.resolve("Backup.CPH"))));
        assertEquals("Encrypted files", ContainerName.suggestFor(List.of(directory.getRoot())));
    }

    @ParameterizedTest
    @CsvSource({"Report, Report.cph", "'  Report ', Report.cph", "Report.cph, Report.cph", "Report.CPH, Report.CPH",
            "Report.pdf, Report.pdf.cph"})
    void extensionIsAddedOnce(String name, String filename) {
        assertEquals(filename, ContainerName.toFilename(name));
    }

    @Test
    void ordinaryNameIsValid() {
        assertTrue(ContainerName.isValid("Report 2027"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "a/b", "a\\b", "what?", "CON", ".cph", " .CPH "})
    void unusableNamesAreRejected(String name) {
        assertFalse(ContainerName.isValid(name));
    }

    @Test
    void extensionCountsTowardLength() {
        assertTrue(ContainerName.isValid("n".repeat(251)));
        assertFalse(ContainerName.isTooLong("n".repeat(251)));
        assertFalse(ContainerName.isValid("n".repeat(252)));
        assertTrue(ContainerName.isTooLong("n".repeat(252)));
    }
}
