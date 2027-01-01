package com.cipher.operation;

import com.cipher.exception.FileProcessingException;
import org.junit.jupiter.api.Test;

import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FailureTraceTest {

    @Test
    void traceNamesExceptionTypesButNotFiles() {
        NoSuchFileException cause = new NoSuchFileException("C:\\Users\\adam\\secret-plans.txt");
        FileProcessingException failure = new FileProcessingException(cause, Path.of("secret-plans.txt"));

        String trace = FailureTrace.of(failure);

        assertTrue(trace.contains("FileProcessingException"));
        assertTrue(trace.contains("NoSuchFileException"));
        assertFalse(trace.contains("secret-plans"));
    }
}
