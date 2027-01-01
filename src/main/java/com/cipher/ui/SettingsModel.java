package com.cipher.ui;

import com.cipher.config.Settings;
import com.cipher.config.SettingsStore;
import com.cipher.exception.FileProcessingException;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The settings that are in effect, kept in step with the settings file.
 */
public final class SettingsModel {

    private final SettingsStore store;
    private Settings current;

    /**
     * Creates a model from the saved settings.
     *
     * @param store the settings file
     */
    public SettingsModel(SettingsStore store) {
        this.store = store;
        this.current = store.load();
    }

    /**
     * Returns the settings in effect.
     *
     * @return the current settings
     */
    public Settings current() {
        return current;
    }

    /**
     * Changes the settings and saves them. The change stays in effect for the session even if saving fails.
     *
     * @param settings the new settings
     * @throws FileProcessingException if the settings cannot be saved
     */
    public void update(Settings settings) {
        if (!settings.equals(current)) {
            current = settings;
            store.save(settings);
        }
    }

    /**
     * Returns a configured directory if it can currently be used.
     *
     * @param configured the directory from the settings, which may be empty or refer to a disconnected drive
     * @return the directory, or an empty result if it does not exist
     */
    static Optional<Path> existingDirectory(String configured) {
        try {
            return Optional.of(configured).filter(text -> !text.isBlank()).map(Path::of).filter(Files::isDirectory);
        } catch (InvalidPathException _) {
            return Optional.empty();
        }
    }
}
