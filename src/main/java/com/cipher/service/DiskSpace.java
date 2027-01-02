package com.cipher.service;

import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Detects a lack of disk space, both before writing and after a write has failed.
 */
final class DiskSpace {

    private static final long EXHAUSTED_THRESHOLD_BYTES = 2L << 20;

    private DiskSpace() {
        // Prevents instantiation because all checks are stateless.
    }

    /**
     * Requires that a directory has room for additional data.
     *
     * @param directory     the destination directory
     * @param requiredBytes the number of bytes that will be written
     * @throws FileProcessingException if the volume has less free space than required
     */
    static void require(Path directory, long requiredBytes) {
        try {
            if (hasLessThan(requiredBytes, directory)) {
                throw new FileProcessingException(FileProblem.INSUFFICIENT_SPACE, directory);
            }
        } catch (IOException e) {
            throw new FileProcessingException(e, directory);
        }
    }

    /**
     * Explains a failed write. Java reports a full volume only through a localized message, so the free space is
     * measured instead.
     *
     * @param failure the failure reported by the filesystem
     * @param output  the file or directory that was being written
     * @return the exception to throw
     */
    static FileProcessingException explainWriteFailure(IOException failure, Path output) {
        var problem = FileProblem.classify(failure);
        boolean exhausted = problem == FileProblem.INPUT_OUTPUT_FAILURE && isExhausted(directoryOf(output));
        return new FileProcessingException(exhausted ? FileProblem.INSUFFICIENT_SPACE : problem, output, failure);
    }

    private static Path directoryOf(Path output) {
        return output.getParent() == null ? output : output.getParent(); // The output can be an entire drive.
    }

    private static boolean isExhausted(Path directory) {
        try {
            return hasLessThan(EXHAUSTED_THRESHOLD_BYTES, directory);
        } catch (IOException _) {
            return false; // The original failure is reported unchanged if the free space is unknown.
        }
    }

    private static boolean hasLessThan(long byteCount, Path directory) throws IOException {
        return Files.getFileStore(directory).getUsableSpace() < byteCount;
    }
}
