package com.cipher.ui;

import com.cipher.config.Settings;
import com.cipher.config.SettingsStore;
import com.cipher.exception.FileProcessingException;

/**
 * The settings that are in effect, kept in step with the settings file.
 */
public final class SettingsModel {

    private final SettingsStore store;
    private Settings current;
    private boolean saved = true;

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
     * Changes the settings and saves them. The change stays in effect for the session even if saving fails,
     * and the next call tries again.
     *
     * @param settings the new settings
     * @throws FileProcessingException if the settings cannot be saved
     */
    public void update(Settings settings) {
        if (!saved || !settings.equals(current)) {
            current = settings;
            saved = false;
            store.save(settings);
            saved = true;
        }
    }
}
