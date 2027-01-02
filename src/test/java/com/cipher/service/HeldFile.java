package com.cipher.service;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Keeps a file open so that Windows refuses to delete it, as a virus scanner might.
 */
record HeldFile(Path path, RandomAccessFile handle) implements AutoCloseable {

    static HeldFile of(Path path) {
        try {
            return new HeldFile(path, new RandomAccessFile(path.toFile(), "r"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static HeldFile onlyOneIn(Path directory) {
        try (var files = Files.list(directory)) {
            return of(files.findFirst().orElseThrow());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void close() {
        try {
            handle.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
