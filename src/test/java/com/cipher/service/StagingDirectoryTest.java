package com.cipher.service;

import com.cipher.exception.LeftoverContents;
import com.cipher.exception.LeftoverOutputException;
import com.cipher.exception.OperationCancelledException;
import com.cipher.operation.LeftoverOutput;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StagingDirectoryTest {

    @TempDir
    private Path destination;
    private StagingDirectory staging;
    private Path blocked;

    @BeforeEach
    void createContents() throws IOException {
        staging = StagingDirectory.create(destination);
        blocked = Files.writeString(staging.location().resolve("a.txt"), "a");
        Path folder = Files.createDirectory(staging.location().resolve("folder"));
        Files.writeString(folder.resolve("b.txt"), "b");
    }

    @Test
    void closingDeletesEverything() {
        staging.close();

        assertFalse(Files.exists(staging.location()));
    }

    @Test
    void missingDirectoryCountsAsDeleted() {
        staging.close();

        staging.close();

        assertFalse(Files.exists(staging.location()));
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void blockedFileDoesNotProtectOthers() throws IOException {
        try (var _ = HeldFile.of(blocked)) {
            var leftover = assertThrows(LeftoverOutputException.class, staging::close);

            assertEquals(staging.location(), leftover.path());
            assertEquals(Map.of("a.txt", "a"), ServiceFixture.contentsOf(staging.location()));
        }
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void brieflyBlockedFileIsDeleted() {
        HeldFile file = HeldFile.of(blocked);
        CompletableFuture.runAsync(file::close, CompletableFuture.delayedExecutor(300, TimeUnit.MILLISECONDS));

        staging.close();

        assertFalse(Files.exists(staging.location()));
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void originalReasonIsKept() {
        try (var _ = HeldFile.of(blocked)) {
            var failure = assertThrows(OperationCancelledException.class, () -> {
                try (var _ = staging) {
                    throw new OperationCancelledException();
                }
            });

            assertEquals(Optional.of(new LeftoverOutput(staging.location(), LeftoverContents.DECRYPTED)),
                    LeftoverOutput.of(failure));
        }
    }
}
