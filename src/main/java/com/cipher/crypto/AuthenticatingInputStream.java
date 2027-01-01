package com.cipher.crypto;

import com.cipher.exception.ContainerAuthenticationException;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;

/**
 * Separates authentication failures from ordinary I/O failures in a Tink decrypting stream.
 *
 * <p>Tink reports both as {@link IOException}. Authentication failures carry a {@link GeneralSecurityException} as
 * their cause, and this stream converts those to {@link ContainerAuthenticationException}.
 */
final class AuthenticatingInputStream extends FilterInputStream {

    AuthenticatingInputStream(InputStream decryptingStream) {
        super(decryptingStream);
    }

    @Override
    public int read() throws IOException {
        byte[] single = new byte[1];
        return read(single, 0, 1) < 0 ? -1 : Byte.toUnsignedInt(single[0]);
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
        try {
            return in.read(buffer, offset, length);
        } catch (IOException e) {
            if (e.getCause() instanceof GeneralSecurityException) {
                throw new ContainerAuthenticationException(e);
            }

            throw e;
        }
    }

    /**
     * Skips data by reading it, so that skipped segments are authenticated like any others.
     */
    @Override
    public long skip(long count) throws IOException {
        long remaining = count;
        while (remaining > 0 && read() >= 0) {
            remaining--;
        }

        return count - remaining;
    }
}
