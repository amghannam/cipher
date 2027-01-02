package com.cipher.service;

import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

/**
 * Detects files that are too large for the filesystem of their destination before they are written.
 */
final class FileSizeLimit {

    /**
     * The names that Windows, Linux, and macOS use for the FAT family. They do not include exFAT, which has no
     * practical limit.
     */
    private static final Set<String> LIMITED_FILESYSTEMS = Set.of("fat", "fat16", "fat32", "vfat", "msdos");
    private static final long LARGEST_FILE_BYTES = (1L << 32) - 1;

    private FileSizeLimit() {
        // Prevents instantiation because the check is stateless.
    }

    /**
     * Requires that a directory can store a file of a given size.
     *
     * @param directory the destination directory
     * @param fileBytes the size of the largest file that will be written
     * @throws FileProcessingException if the filesystem does not support files of this size
     */
    static void require(Path directory, long fileBytes) {
        try {
            if (isExceeded(Files.getFileStore(directory).type(), fileBytes)) {
                throw new FileProcessingException(FileProblem.TOO_LARGE_FOR_DRIVE, directory);
            }
        } catch (IOException e) {
            throw new FileProcessingException(e, directory);
        }
    }

    /**
     * Returns whether a file is too large for a filesystem.
     *
     * @param filesystem the name of the filesystem
     * @param fileBytes  the size of the file
     * @return {@code true} if the filesystem is known to be unable to store the file
     */
    static boolean isExceeded(String filesystem, long fileBytes) {
        return fileBytes > LARGEST_FILE_BYTES && LIMITED_FILESYSTEMS.contains(filesystem.toLowerCase(Locale.ROOT));
    }
}
