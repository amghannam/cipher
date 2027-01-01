package com.cipher.config;

import com.cipher.exception.FileProcessingException;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

/**
 * Loads and saves settings as a JSON file.
 *
 * <p>Loading never fails: a missing or unreadable file yields the default settings, and individual values that are
 * missing or have the wrong type yield their defaults. Unknown values are ignored.
 */
public final class SettingsStore {

    private static final Logger LOGGER = LoggerFactory.getLogger(SettingsStore.class);
    private static final String FILENAME = "settings.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;

    /**
     * Creates a store.
     *
     * @param configurationDirectory the directory for the settings file, which is created when settings are saved
     */
    public SettingsStore(Path configurationDirectory) {
        this.file = configurationDirectory.resolve(FILENAME);
    }

    /**
     * Loads the settings.
     *
     * @return the saved settings, completed with defaults
     */
    public Settings load() {
        JsonObject values = GSON.toJsonTree(Settings.defaults()).getAsJsonObject();
        try {
            JsonElement saved = GSON.fromJson(Files.readString(file), JsonElement.class);
            if (saved != null && saved.isJsonObject()) {
                overlay(values, saved.getAsJsonObject());
            }
        } catch (NoSuchFileException _) {
            LOGGER.debug("No settings file exists yet");
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("The settings file could not be read, using defaults ({})", e.getClass().getSimpleName());
        }

        return GSON.fromJson(values, Settings.class);
    }

    /**
     * Saves the settings. The previous file stays intact if saving fails.
     *
     * @param settings the settings
     * @throws FileProcessingException if the file cannot be written
     */
    public void save(Settings settings) {
        try {
            FileReplacement.write(file, GSON.toJson(settings));
        } catch (IOException e) {
            throw new FileProcessingException(e, file);
        }
    }

    private static void overlay(JsonObject defaults, JsonObject saved) {
        for (String name : defaults.keySet()) {
            JsonElement defaultValue = defaults.get(name);
            JsonElement savedValue = saved.get(name);

            if (defaultValue.isJsonObject() && savedValue != null && savedValue.isJsonObject()) {
                overlay(defaultValue.getAsJsonObject(), savedValue.getAsJsonObject());
            } else if (hasSameType(defaultValue, savedValue)) {
                defaults.add(name, savedValue);
            }
        }
    }

    private static boolean hasSameType(JsonElement expected, JsonElement actual) {
        if (actual == null || !actual.isJsonPrimitive() || !expected.isJsonPrimitive()) {
            return false;
        }

        return expected.getAsJsonPrimitive().isBoolean() == actual.getAsJsonPrimitive().isBoolean()
                && expected.getAsJsonPrimitive().isString() == actual.getAsJsonPrimitive().isString();
    }
}
