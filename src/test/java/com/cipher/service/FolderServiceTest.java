package com.cipher.service;

import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FolderServiceTest {

    private static final Instant MODIFIED = Instant.parse("2026-01-02T03:04:05Z");

    @TempDir
    private Path directory;

    @Test
    void listingDescribesFile() throws IOException {
        var file = Files.writeString(directory.resolve("file"), "12345");
        Files.setLastModifiedTime(file, FileTime.from(MODIFIED));

        var listing = FolderService.list(directory);

        assertEquals(new FolderListing(directory, List.of(new FileDetails(file, false, false, 5, MODIFIED))), listing);
    }

    @Test
    void listedFolderHasNoSize() throws IOException {
        Files.writeString(Files.createDirectory(directory.resolve("folder")).resolve("file"), "12345");

        var details = FolderService.list(directory).files().getFirst();

        assertTrue(details.folder());
        assertEquals(0, details.size());
    }

    @Test
    void pathOfFileListsItsFolder() throws IOException {
        var file = Files.createFile(directory.resolve("file"));

        assertEquals(FolderService.list(directory), FolderService.list(file));
    }

    @Test
    void missingFolderIsReported() {
        var failure = assertThrows(
                FileProcessingException.class, () -> FolderService.list(directory.resolve("missing")));

        assertEquals(FileProblem.NOT_FOUND, failure.problem());
    }

    @Test
    void fallbackReplacesOnlyMissingFolder() throws IOException {
        var folder = Files.createDirectory(directory.resolve("folder"));

        assertEquals(folder, FolderService.listExisting(folder, directory).folder());
        assertEquals(directory, FolderService.listExisting(directory.resolve("missing"), directory).folder());
    }

    @Test
    void folderIsCreated() {
        var folder = directory.resolve("new");

        assertEquals(Optional.of(folder), FolderService.create(directory, "new"));
        assertTrue(Files.isDirectory(folder));
    }

    @Test
    void usedNameChangesNothing() throws IOException {
        var file = Files.writeString(directory.resolve("used"), "contents");
        var inner = Files.createFile(Files.createDirectory(directory.resolve("folder")).resolve("inner"));

        assertEquals(Optional.empty(), FolderService.create(directory, "used"));
        assertEquals(Optional.empty(), FolderService.create(directory, "folder"));
        assertEquals("contents", Files.readString(file));
        assertTrue(Files.exists(inner));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "..", "a/b", "../outside", "NUL"})
    void unsafeNameIsRejected(String name) {
        var failure = assertThrows(FileProcessingException.class, () -> FolderService.create(directory, name));

        assertEquals(FileProblem.UNSUPPORTED_NAME, failure.problem());
    }

    @Test
    void missingParentIsReported() {
        var failure = assertThrows(
                FileProcessingException.class, () -> FolderService.create(directory.resolve("missing"), "new"));

        assertEquals(FileProblem.NOT_FOUND, failure.problem());
    }
}
