package com.cipher.service;

import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.exception.LeftoverContents;
import com.cipher.exception.LeftoverOutputException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * An output file that appears under its final name only when it is committed.
 *
 * <p>Data is written to a temporary file in the destination directory. Closing a pending file that was not committed
 * deletes the temporary file. Partial output therefore never appears under the final name, and a temporary file remains
 * only if it cannot be deleted, which a {@link LeftoverOutputException} reports.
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

    /**
     * Deletes the temporary file unless it was committed.
     *
     * @throws LeftoverOutputException if the temporary file remains
     */
    @Override
    public void close() {
        if (committed) {
            return;
        }

        try {
            channel.close();
        } catch (IOException e) {
            LOGGER.debug("A temporary file could not be closed ({})", e.getClass().getSimpleName());
        }

        TemporaryOutput.discard(temporary, LeftoverContents.ENCRYPTED);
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
        OutputDirectory.requireExisting(target.getParent());
        boolean taken = Files.exists(target, LinkOption.NOFOLLOW_LINKS);
        if (taken && !(replaceExisting && isReplaceable(target))) {
            throw new FileProcessingException(FileProblem.ALREADY_EXISTS, target);
        }

        try {
            return new PendingFile(target, replaceExisting);
        } catch (IOException e) {
            throw DiskSpace.explainWriteFailure(e, target);
        }
    }

    /**
     * Returns whether a file can take the place of what a path refers to. Directories are never replaced.
     *
     * @param target the path
     * @return {@code true} if the path refers to an existing file
     */
    static boolean isReplaceable(Path target) {
        return Files.exists(target) && !Files.isDirectory(target);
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
     * Returns the temporary file, which can be read once it is complete.
     *
     * @return the temporary location
     */
    Path location() {
        return temporary;
    }

    /**
     * Flushes the data to the storage device. Nothing can be written afterward.
     *
     * @throws FileProcessingException if the data cannot be stored
     */
    void complete() {
        try {
            channel.force(true);
            channel.close();
        } catch (IOException e) {
            throw DiskSpace.explainWriteFailure(e, target);
        }
    }

    /**
     * Gives the completed file its final name.
     *
     * @throws FileProcessingException if the target came into existence meanwhile, or the file cannot be renamed
     */
    void commit() {
        try {
            if (replaceExisting) {
                TolerantFiles.move(
                        temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } else {
                TolerantFiles.move(temporary, target);
            }

            committed = true;
        } catch (IOException e) {
            throw DiskSpace.explainWriteFailure(e, target);
        }
    }
}
