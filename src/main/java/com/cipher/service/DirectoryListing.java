package com.cipher.service;

import com.cipher.exception.FileProcessingException;
import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Lists the contents of directories.
 */
public final class DirectoryListing {

    private DirectoryListing() {
        // Prevents instantiation because listing is stateless.
    }

    /**
     * Lists the files and directories directly inside a directory.
     *
     * @param directory the directory
     * @return the paths in no particular order
     * @throws FileProcessingException if the directory cannot be read
     */
    public static List<Path> of(Path directory) {
        var children = new ArrayList<Path>();
        try (var stream = Files.newDirectoryStream(directory)) {
            stream.forEach(children::add);
        } catch (DirectoryIteratorException e) {
            throw new FileProcessingException(e.getCause(), directory);
        } catch (IOException e) {
            throw new FileProcessingException(e, directory);
        }

        return children;
    }
}
