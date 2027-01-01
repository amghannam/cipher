package com.cipher.service;

import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * An output file that appears under its final name only when it is committed.
 *
 * <p>Data is written to a temporary file in the destination directory. Closing a pending file that was not committed
 * deletes the temporary file, so a failed or cancelled operation leaves no partial output.
 */
final class PendingFile implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(PendingFile.class);

    private final Path target;
    private final boolean replaceExisting;
    private final Path temporary;
    private final FileChannel channel;
    private boolean committed;

    private PendingFile(Path target, boolean replaceExisting) throws IOException {
        this.target = target;
        this.replaceExisting = replaceExisting;
        this.temporary = target.resolveSibling(TemporaryName.next());
        this.channel = FileChannel.open(temporary, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    }

    @Override
    public void close() {
        if (committed) {
            return;
        }

        try {
            channel.close();
            Files.deleteIfExists(temporary);
        } catch (IOException e) {
            LOGGER.warn("A temporary file could not be deleted ({})", e.getClass().getSimpleName());
        }
    }

    /**
     * Creates the temporary file for an output file.
     *
     * @param target          the absolute path of the final file
     * @param replaceExisting whether the user approved replacing an existing file
     * @return the pending file
     * @throws FileProcessingException if the target exists without approval, or the destination is not writable
     */
    static PendingFile create(Path target, boolean replaceExisting) {
        if (!Files.isDirectory(target.getParent())) {
            throw new FileProcessingException(FileProblem.NOT_FOUND, target.getParent());
        }

        boolean exists = Files.exists(target, LinkOption.NOFOLLOW_LINKS);
        if (exists && (!replaceExisting || Files.isDirectory(target))) {
            throw new FileProcessingException(FileProblem.ALREADY_EXISTS, target);
        }

        try {
            return new PendingFile(target, replaceExisting);
        } catch (IOException e) {
            throw DiskSpace.explainWriteFailure(e, target);
        }
    }

    /**
     * Returns the stream that receives the data. The caller must not close it.
     *
     * @return the output stream
     */
    OutputStream stream() {
        return Channels.newOutputStream(channel);
    }

    /**
     * Flushes the data to the storage device and gives the file its final name.
     *
     * @throws FileProcessingException if the target came into existence meanwhile, or the file cannot be renamed
     */
    void commit() {
        try {
            channel.force(true);
            channel.close();
            if (replaceExisting) {
                OutputMove.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } else {
                OutputMove.move(temporary, target);
            }

            committed = true;
        } catch (IOException e) {
            throw DiskSpace.explainWriteFailure(e, target);
        }
    }
}
