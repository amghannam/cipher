package com.cipher.service;

import com.cipher.container.EntryPath;
import com.cipher.container.EntryType;
import com.cipher.container.ManifestEntry;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class DecryptionServiceTest {

    @TempDir
    private Path directory;

    @Test
    void refusedModificationTimeIsTolerated() {
        var entry = new ManifestEntry(EntryType.FILE, EntryPath.parse("a.txt"), 0, 0);
        Path missing = directory.resolve("a.txt"); // Fails like a drive that refuses the change.

        assertDoesNotThrow(() -> DecryptionService.restoreTime(entry, missing));
    }
}
