package com.cipher.container;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Protects a stream that belongs to the caller from being closed together with a stream that wraps it.
 *
 * <p>The payload encryption writes its final segment when it is closed and would also close the destination, which must
 * stay open so that the caller can flush it to the storage device.
 */
final class UnclosedOutputStream extends FilterOutputStream {

    UnclosedOutputStream(OutputStream output) {
        super(output);
    }

    @Override
    public void write(byte[] buffer, int offset, int length) throws IOException {
        out.write(buffer, offset, length);
    }

    @Override
    public void close() throws IOException {
        flush();
    }
}
