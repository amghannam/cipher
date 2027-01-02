package com.cipher.service;

import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PendingFileTest {

    @TempDir
    private Path directory;

    @Test
    void onlyExistingFilesAreReplaceable() throws Exception {
        var file = Files.createFile(directory.resolve("file.cph"));

        assertTrue(PendingFile.isReplaceable(file));
        assertFalse(PendingFile.isReplaceable(directory));
        assertFalse(PendingFile.isReplaceable(directory.resolve("missing.cph")));
    }

    @Test
    void directoryIsNotReplacedDespiteApproval() {
        var failure = assertThrows(FileProcessingException.class, () -> PendingFile.create(directory, true));

        assertEquals(FileProblem.ALREADY_EXISTS, failure.problem());
    }
}
