package com.cipher.ui;

import com.cipher.exception.FileProcessingException;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A file or folder as the file browser shows it.
 *
 * @param path     the absolute path
 * @param folder   whether the entry can be opened as a folder
 * @param hidden   whether the operating system hides the entry by default
 * @param size     the number of bytes of a file, or zero for a folder
 * @param modified the time of the last change
 */
record FolderEntry(Path path, boolean folder, boolean hidden, long size, Instant modified) {

    /**
     * Lists the contents of a folder. Entries whose attributes cannot be read, such as broken links, are left out.
     *
     * @param folder the folder
     * @return the entries in no particular order
     * @throws FileProcessingException if the folder cannot be read
     */
    static List<FolderEntry> list(Path folder) {
        List<FolderEntry> entries = new ArrayList<>();
        try (DirectoryStream<Path> paths = Files.newDirectoryStream(folder)) {
            paths.forEach(path -> read(path).ifPresent(entries::add));
        } catch (DirectoryIteratorException e) {
            throw new FileProcessingException(e.getCause(), folder);
        } catch (IOException e) {
            throw new FileProcessingException(e, folder);
        }

        return entries;
    }

    /**
     * Returns the name without its location.
     *
     * @return the filename
     */
    String name() {
        return path.getFileName().toString();
    }

    private static Optional<FolderEntry> read(Path path) {
        try {
            BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class);
            boolean folder = attributes.isDirectory();
            return Optional.of(new FolderEntry(path, folder, Files.isHidden(path), folder ? 0 : attributes.size(),
                    attributes.lastModifiedTime().toInstant()));
        } catch (IOException _) {
            return Optional.empty();
        }
    }
}
