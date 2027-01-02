package com.cipher.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileCacheTest {

    @TempDir
    private Path directory;

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void windowsAcceptsAnyFilename() throws IOException {
        Path file = Files.writeString(directory.resolve("\u00FC \u65E5 \uD83D\uDD12" + "x".repeat(200)), "contents");

        assertTrue(FileCache.discard(file));
        assertEquals("contents", Files.readString(file));
    }

    @Test
    void fileCanBeReplacedAfterward() throws IOException {
        Path file = Files.writeString(directory.resolve("file"), "old");
        Path replacement = Files.writeString(directory.resolve("replacement"), "new");

        FileCache.discard(file);
        Files.move(replacement, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);

        assertEquals("new", Files.readString(file));
    }

    @Test
    void missingFileIsIgnored() {
        assertFalse(FileCache.discard(directory.resolve("missing")));
    }
}
