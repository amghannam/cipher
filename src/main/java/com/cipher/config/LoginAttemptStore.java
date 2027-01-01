package com.cipher.config;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

/**
 * Keeps failed sign-in attempts in a JSON file, which all running instances share.
 *
 * <p>No operation fails: a missing or unreadable file counts as no attempts, so that damage cannot lock the user out.
 * If the file cannot be written, the attempts are remembered until the application closes.
 */
public final class LoginAttemptStore {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoginAttemptStore.class);
    private static final String FILENAME = "login.json";
    private static final Gson GSON = new Gson();

    private final Path file;
    private LoginAttempts unsaved;

    /**
     * Creates a store.
     *
     * @param configurationDirectory the directory for the file, which is created when attempts are saved
     */
    public LoginAttemptStore(Path configurationDirectory) {
        this.file = configurationDirectory.resolve(FILENAME);
    }

    /**
     * Loads the recorded attempts.
     *
     * @return the attempts
     */
    public LoginAttempts load() {
        if (unsaved != null) {
            return unsaved;
        }

        try {
            LoginAttempts saved = GSON.fromJson(Files.readString(file), LoginAttempts.class);
            return saved == null ? LoginAttempts.NONE : saved;
        } catch (NoSuchFileException _) {
            return LoginAttempts.NONE;
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("The sign-in attempts could not be read ({})", e.getClass().getSimpleName());
            return LoginAttempts.NONE;
        }
    }

    /**
     * Replaces the recorded attempts.
     *
     * @param attempts the attempts
     */
    public void save(LoginAttempts attempts) {
        try {
            FileReplacement.write(file, GSON.toJson(attempts));
            unsaved = null;
        } catch (IOException e) {
            unsaved = attempts;
            LOGGER.warn("The sign-in attempts could not be saved ({})", e.getClass().getSimpleName());
        }
    }
}
