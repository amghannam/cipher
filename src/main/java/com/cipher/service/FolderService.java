package com.cipher.service;

import com.cipher.container.EntryPath;
import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Optional;

/**
 * Lists and creates folders for the file browser. It never opens a file.
 *
 * <p>A drive can take seconds to respond, so the methods must not be called on a thread that the interface needs.
 */
public final class FolderService {

    private FolderService() {
        // Prevents instantiation because the service is stateless.
    }

    /**
     * Lists the folder that a path leads to. For a file, this is the folder that contains it.
     *
     * @param path the absolute path of a folder or file
     * @return the contents, without files whose details cannot be read, such as broken links
     * @throws FileProcessingException if the folder cannot be read
     */
    public static FolderListing list(Path path) {
        return read(Files.isRegularFile(path) ? path.getParent() : path);
    }

    /**
     * Lists a folder, or another one if the first does not exist, such as on a disconnected drive.
     *
     * @param preferred the folder to list if it exists
     * @param fallback  the folder to list otherwise
     * @return the contents, without files whose details cannot be read, such as broken links
     * @throws FileProcessingException if the folder cannot be read
     */
    public static FolderListing listExisting(Path preferred, Path fallback) {
        return read(Files.isDirectory(preferred) ? preferred : fallback);
    }

    /**
     * Creates a folder. Nothing that already exists is changed.
     *
     * @param parent the existing folder that will contain the new one
     * @param name   the name of the new folder
     * @return the new folder, or an empty result if the name is already in use
     * @throws FileProcessingException if the name is unsafe or the folder cannot be created
     */
    public static Optional<Path> create(Path parent, String name) {
        if (!EntryPath.isSafeName(name)) {
            throw new FileProcessingException(FileProblem.UNSUPPORTED_NAME, parent);
        }

        var folder = parent.resolve(name);
        try {
            return Optional.of(Files.createDirectory(folder));
        } catch (FileAlreadyExistsException _) {
            return Optional.empty();
        } catch (IOException e) {
            throw new FileProcessingException(e, folder);
        }
    }

    private static FolderListing read(Path folder) {
        var files = DirectoryListing.of(folder).stream()
                .map(FolderService::readDetails)
                .flatMap(Optional::stream)
                .toList();
        return new FolderListing(folder, files);
    }

    private static Optional<FileDetails> readDetails(Path path) {
        try {
            var attributes = Files.readAttributes(path, BasicFileAttributes.class);
            boolean folder = attributes.isDirectory();
            return Optional.of(new FileDetails(path, folder, Files.isHidden(path), folder ? 0 : attributes.size(),
                    attributes.lastModifiedTime().toInstant()));
        } catch (IOException _) {
            return Optional.empty();
        }
    }
}
