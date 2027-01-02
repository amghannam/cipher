package com.cipher.service;

import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.OperationMonitor;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;

/**
 * Copies file contents between streams with a fixed buffer while reporting progress and honoring cancellation.
 *
 * <p>Read failures are attributed to the source and write failures to the target, so that the user is told which
 * file caused the problem.
 */
final class ContentCopier {

    private static final int BUFFER_LENGTH_BYTES = 1 << 17;

    private final byte[] buffer = new byte[BUFFER_LENGTH_BYTES];
    private final OperationMonitor monitor;

    ContentCopier(OperationMonitor monitor) {
        this.monitor = monitor;
    }

    /**
     * A stream together with the file it belongs to.
     *
     * @param <S>    the stream type
     * @param stream the stream
     * @param file   the file to name in failure reports
     */
    record Endpoint<S>(S stream, Path file) {
    }

    /**
     * Copies up to a given number of bytes.
     *
     * @param source    the stream to read
     * @param target    the stream to write
     * @param byteCount the number of bytes to copy
     * @return {@code true} if all bytes were copied, or {@code false} if the source ended early
     * @throws FileProcessingException if reading or writing fails
     */
    boolean copy(Endpoint<InputStream> source, Endpoint<OutputStream> target, long byteCount) {
        long remaining = byteCount;
        while (remaining > 0) {
            int count = read(source, (int) Math.min(buffer.length, remaining));

            if (count < 0) {
                return false;
            }

            write(target, count);
            remaining -= count;
            monitor.advance(count);
        }

        return true;
    }

    /**
     * Copies contents out of a container, which holds all bytes that its manifest declares.
     *
     * @param source    the contents of the container
     * @param target    the destination
     * @param byteCount the number of bytes that the manifest declares
     * @throws ContainerFormatException if the container ends early
     */
    void copyFromContainer(Endpoint<InputStream> source, Endpoint<OutputStream> target, long byteCount) {
        if (!copy(source, target, byteCount)) {
            throw new ContainerFormatException(ContainerProblem.TRUNCATED);
        }
    }

    /**
     * Reads contents of a container without keeping them, which still authenticates them.
     *
     * @param source    the contents of the container
     * @param byteCount the number of bytes that the manifest declares
     * @throws ContainerFormatException if the container ends early
     */
    void discardFromContainer(Endpoint<InputStream> source, long byteCount) {
        copyFromContainer(source, new Endpoint<>(OutputStream.nullOutputStream(), source.file()), byteCount);
    }

    private int read(Endpoint<InputStream> source, int limit) {
        try {
            return source.stream().read(buffer, 0, limit);
        } catch (IOException e) {
            throw new FileProcessingException(e, source.file());
        }
    }

    private void write(Endpoint<OutputStream> target, int count) {
        try {
            target.stream().write(buffer, 0, count);
        } catch (IOException e) {
            throw DiskSpace.explainWriteFailure(e, target.file());
        }
    }
}
