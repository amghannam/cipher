package com.cipher.ui;

import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.FailureDescription;
import java.awt.Desktop;
import java.awt.Desktop.Action;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Shows the results of operations in the file manager of the operating system.
 */
final class DesktopFolders {

    private DesktopFolders() {
        // Prevents instantiation because the file manager is a system-wide service.
    }

    /**
     * Opens the folder of a result and highlights the item in it. If the item is gone, or if the system cannot
     * highlight items, only the folder opens.
     *
     * @param location  the result, which the user may have moved or deleted in the meantime
     * @param onFailure the receiver of a failure
     */
    static void open(ResultLocation location, Consumer<FailureDescription> onFailure) {
        BackgroundTasks.run(() -> {
            openNow(location);
            return location;
        }, _ -> {
        }, onFailure);
    }

    /**
     * Returns the command that highlights an item in Windows Explorer.
     *
     * <p>Explorer splits its arguments at commas, so the path is always quoted and separate from the option.
     *
     * @param systemRoot the directory of Windows
     * @param item       the file or folder
     * @return the program and its arguments
     */
    static List<String> explorerCommand(Path systemRoot, Path item) {
        return List.of(systemRoot.resolve("explorer.exe").toString(), "/select,", "\"" + item + "\"");
    }

    private static void openNow(ResultLocation location) {
        Path folder = location.folder();
        if (!Files.isDirectory(folder)) {
            throw new FileProcessingException(FileProblem.FOLDER_MISSING, folder);
        }

        try {
            Optional<Path> item = location.item().filter(Files::exists);
            if (item.isEmpty() || !highlight(item.get())) {
                Desktop.getDesktop().open(folder.toFile());
            }
        } catch (IOException e) {
            throw new FileProcessingException(FileProblem.FOLDER_NOT_OPENED, folder, e);
        }
    }

    private static boolean highlight(Path item) throws IOException {
        if (Desktop.getDesktop().isSupported(Action.BROWSE_FILE_DIR)) {
            Desktop.getDesktop().browseFileDirectory(item.toFile());
            return true;
        }

        String systemRoot = System.getenv("SystemRoot"); // Only Windows defines it, where Java lacks this feature.
        if (systemRoot == null) {
            return false;
        }

        new ProcessBuilder(explorerCommand(Path.of(systemRoot), item)).start();
        return true;
    }
}
