package com.cipher.service;

import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A temporary directory that becomes the extraction result in a single rename.
 *
 * <p>The directory is created next to its final location because only a rename within one volume is atomic. On systems
 * with POSIX permissions, only the owner can access it. On Windows it inherits the permissions of the destination.
 * Closing a staging directory that was not committed deletes it with everything inside.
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

    @Override
    public void close() {
        if (committed) {
            return;
        }

        try {
            Files.walkFileTree(location, new DeletingVisitor());
        } catch (IOException e) {
            LOGGER.warn("A staging directory could not be deleted ({})", e.getClass().getSimpleName());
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
        if (!Files.isDirectory(destination)) {
            throw new FileProcessingException(FileProblem.NOT_FOUND, destination);
        }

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
            Path target = destination.resolve(NumberedName.forDirectory(preferredName, this::isTaken));
            try {
                OutputMove.move(location, target);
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
                ? new FileAttribute<?>[] {
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString(OWNER_ONLY))}
                : new FileAttribute<?>[0];
    }

    private static final class DeletingVisitor extends SimpleFileVisitor<Path> {

        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
            Files.delete(file);
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult postVisitDirectory(Path directory, IOException failure) throws IOException {
            if (failure != null) {
                throw failure;
            }

            Files.delete(directory);
            return FileVisitResult.CONTINUE;
        }
    }
}
