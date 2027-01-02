package com.cipher.service;

import com.cipher.exception.FileProcessingException;
import com.cipher.exception.LeftoverContents;
import com.cipher.exception.LeftoverOutputException;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A temporary directory that becomes the extraction result in a single rename.
 *
 * <p>The directory is created next to its final location because only a rename within one volume is atomic. On systems
 * with POSIX permissions, only the owner can access it. On Windows it inherits the permissions of the destination.
 * Closing a staging directory that was not committed deletes it with everything inside. If other programs prevent that,
 * a {@link LeftoverOutputException} reports what remains.
 */
final class StagingDirectory implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(StagingDirectory.class);
    private static final String OWNER_ONLY = "rwx------";

    private final Path destination;
    private final Path location;
    private boolean committed;

    private StagingDirectory(Path destination) throws IOException {
        this.destination = destination;
        this.location = Files.createDirectory(destination.resolve(TemporaryName.next()), permissionsFor(destination));
    }

    /**
     * Deletes the directory unless it was committed.
     *
     * @throws LeftoverOutputException if the directory or some of its contents remain
     */
    @Override
    public void close() {
        if (!committed) {
            TemporaryOutput.discard(location, LeftoverContents.DECRYPTED);
        }
    }

    /**
     * Creates a staging directory.
     *
     * @param destination the absolute path of the directory that will contain the result
     * @return the staging directory
     * @throws FileProcessingException if the destination does not exist or is not writable
     */
    static StagingDirectory create(Path destination) {
        OutputDirectory.requireExisting(destination);
        try {
            return new StagingDirectory(destination);
        } catch (IOException e) {
            throw DiskSpace.explainWriteFailure(e, destination);
        }
    }

    /**
     * Returns the directory to write to.
     *
     * @return the temporary location
     */
    Path location() {
        return location;
    }

    /**
     * Gives the directory its final name. A number is appended if the name is taken, so nothing is ever overwritten.
     *
     * @param preferredName the preferred directory name
     * @return the final location
     * @throws FileProcessingException if the directory cannot be renamed
     */
    Path commit(String preferredName) {
        while (true) {
            var target = destination.resolve(NumberedName.forDirectory(preferredName, this::isTaken));
            try {
                TolerantFiles.move(location, target);
                committed = true;
                return target;
            } catch (FileAlreadyExistsException _) {
                LOGGER.debug("The output name was taken by another program, trying the next one");
            } catch (IOException e) {
                throw new FileProcessingException(e, target);
            }
        }
    }

    private boolean isTaken(String name) {
        return Files.exists(destination.resolve(name), LinkOption.NOFOLLOW_LINKS);
    }

    private static FileAttribute<?>[] permissionsFor(Path destination) {
        boolean isPosix = destination.getFileSystem().supportedFileAttributeViews().contains("posix");
        return isPosix
                ? new FileAttribute<?>[]{
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString(OWNER_ONLY))}
                : new FileAttribute<?>[0];
    }
}
