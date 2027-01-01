package com.cipher.ui;

import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.FailureDescription;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Opens directories in the file manager of the operating system.
 */
final class DesktopFolders {

    private DesktopFolders() {
        // Prevents instantiation because the file manager is a system-wide service.
    }

    /**
     * Opens a directory.
     *
     * @param directory the directory, which the user may have moved or deleted in the meantime
     * @param onFailure the receiver of a failure
     */
    static void open(Path directory, Consumer<FailureDescription> onFailure) {
        BackgroundTasks.run(() -> {
            openNow(directory);
            return directory;
        }, _ -> {
        }, onFailure);
    }

    private static void openNow(Path directory) {
        if (!Files.isDirectory(directory)) {
            throw new FileProcessingException(FileProblem.FOLDER_MISSING, directory);
        }

        try {
            Desktop.getDesktop().open(directory.toFile());
        } catch (IOException e) {
            throw new FileProcessingException(FileProblem.FOLDER_NOT_OPENED, directory, e);
        }
    }
}
