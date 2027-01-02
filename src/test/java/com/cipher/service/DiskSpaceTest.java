package com.cipher.service;

import com.cipher.exception.FileProblem;
import java.nio.file.FileSystemException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;

class DiskSpaceTest {

    @TempDir
    private Path directory;

    @Test
    void failureOnEntireDriveIsExplained() {
        Path drive = directory.toAbsolutePath().getRoot();

        var failure = DiskSpace.explainWriteFailure(new FileSystemException("write protected"), drive);

        assertEquals(FileProblem.INPUT_OUTPUT_FAILURE, failure.problem());
        assertEquals(drive, failure.path());
    }
}
