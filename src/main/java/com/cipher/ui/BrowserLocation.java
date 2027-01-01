package com.cipher.ui;

import javax.swing.filechooser.FileSystemView;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * A starting point that the file browser offers, such as the Documents folder or a drive.
 *
 * @param name the displayed name
 * @param path the folder
 */
record BrowserLocation(String name, Path path) {

    /**
     * Finds the personal folders of the user and all available drives.
     *
     * @return the locations in display order
     */
    static List<BrowserLocation> findAll() {
        List<BrowserLocation> locations = new ArrayList<>();
        personalFolders()
                .filter(candidate -> Files.isDirectory(candidate.path()))
                .filter(candidate -> locations.stream().noneMatch(candidate::duplicates))
                .forEachOrdered(locations::add);
        FileSystems.getDefault().getRootDirectories().forEach(root -> {
            if (Files.isDirectory(root)) {
                locations.add(new BrowserLocation(describeDrive(root), root));
            }
        });
        return locations;
    }

    /**
     * Returns the home folder of the user.
     *
     * @return the folder
     */
    static Path home() {
        return Path.of(System.getProperty("user.home")).toAbsolutePath();
    }

    /**
     * Lists candidates, of which the first usable one of each name counts.
     */
    private static Stream<BrowserLocation> personalFolders() {
        Path home = home();
        FileSystemView system = FileSystemView.getFileSystemView();

        // Windows may redirect these folders, for example to OneDrive. Other systems report the home folder instead.
        return Stream.of(
                new BrowserLocation("Home", home),
                new BrowserLocation("Desktop", system.getHomeDirectory().toPath()),
                new BrowserLocation("Desktop", home.resolve("Desktop")),
                new BrowserLocation("Documents", system.getDefaultDirectory().toPath()),
                new BrowserLocation("Documents", home.resolve("Documents")),
                new BrowserLocation("Downloads", home.resolve("Downloads")));
    }

    private boolean duplicates(BrowserLocation other) {
        return name.equals(other.name) || path.equals(other.path);
    }

    private static String describeDrive(Path root) {
        String drive = root.toString().replace("\\", "");
        try {
            String label = Files.getFileStore(root).name();
            return label.isBlank() || label.equals(drive) ? drive : label + " (" + drive + ")";
        } catch (IOException _) {
            return drive;
        }
    }
}
