package com.cipher.service;

import java.io.IOException;
import java.nio.file.CopyOption;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;

/**
 * Renames and deletes output, tolerating brief interference from other programs.
 *
 * <p>On Windows, virus scanners and search indexers open new files for a moment, during which the files and the
 * directories that contain them can neither be renamed nor deleted.
 */
final class TolerantFiles {

    private static final int MAXIMUM_ATTEMPTS = 20;
    private static final Duration RETRY_DELAY = Duration.ofMillis(100);

    private TolerantFiles() {
        // Prevents instantiation because changing files is stateless.
    }

    /**
     * Renames a file or directory within its volume.
     *
     * @param source  the current location
     * @param target  the final location
     * @param options the move options
     * @throws FileAlreadyExistsException if the target exists and the options do not allow replacing it
     * @throws IOException                if the move keeps failing
     */
    static void move(Path source, Path target, CopyOption... options) throws IOException {
        retry(() -> Files.move(source, target, options));
    }

    /**
     * Deletes a file, or a directory with everything inside. An item that cannot be deleted does not protect others.
     *
     * @param location the file or directory, which may already be missing
     * @throws IOException if something remains after all attempts
     */
    static void delete(Path location) throws IOException {
        retry(() -> {
            var visitor = new DeletingVisitor();
            Files.walkFileTree(location, visitor);
            visitor.requireSuccess();
        });
    }

    private static void retry(FileChange change) throws IOException {
        for (int attempt = 1; true; attempt++) {
            try {
                change.perform();
                return;
            } catch (FileAlreadyExistsException e) {
                throw e;
            } catch (FileSystemException e) {
                if (attempt == MAXIMUM_ATTEMPTS || !pause()) {
                    throw e;
                }
            }
        }
    }

    private static boolean pause() {
        try {
            Thread.sleep(RETRY_DELAY);
            return true;
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * A change to the filesystem that other programs can prevent for a moment.
     */
    @FunctionalInterface
    private interface FileChange {

        void perform() throws IOException;
    }

    /**
     * Deletes as much as possible and remembers the first failure.
     */
    private static final class DeletingVisitor extends SimpleFileVisitor<Path> {

        private IOException firstFailure;

        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
            delete(file);
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFileFailed(Path file, IOException failure) {
            remember(failure);
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult postVisitDirectory(Path directory, IOException failure) {
            remember(failure);
            delete(directory);
            return FileVisitResult.CONTINUE;
        }

        private void delete(Path path) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException e) {
                remember(e);
            }
        }

        private void remember(IOException failure) {
            if (firstFailure == null && !(failure instanceof NoSuchFileException)) {
                firstFailure = failure;
            }
        }

        private void requireSuccess() throws IOException {
            if (firstFailure != null) {
                throw firstFailure;
            }
        }
    }
}
