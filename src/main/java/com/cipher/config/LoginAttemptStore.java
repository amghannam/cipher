package com.cipher.config;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Keeps failed sign-in attempts in a JSON file, which all running instances share.
 *
 * <p>No operation fails: a missing or unreadable file counts as no attempts, so that damage cannot lock the user out.
 * If the file cannot be written, the attempts are remembered until the application closes.
 */
public final class LoginAttemptStore {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoginAttemptStore.class);
    private static final String FILENAME = "login.json";

    private final JsonFile file;
    private LoginAttempts unsaved;

    /**
     * Creates a store.
     *
     * @param configurationDirectory the directory for the file, which is created when attempts are saved
     */
    public LoginAttemptStore(Path configurationDirectory) {
        this.file = new JsonFile(configurationDirectory.resolve(FILENAME), new Gson());
    }

    /**
     * Loads the recorded attempts.
     *
     * @return the attempts
     */
    public LoginAttempts load() {
        return unsaved != null ? unsaved : file.read(LoginAttempts.class).orElse(LoginAttempts.NONE);
    }

    /**
     * Replaces the recorded attempts.
     *
     * @param attempts the attempts
     */
    public void save(LoginAttempts attempts) {
        try {
            file.write(attempts);
            unsaved = null;
        } catch (IOException e) {
            unsaved = attempts;
            LOGGER.warn("The sign-in attempts could not be saved ({})", e.getClass().getSimpleName());
        }
    }
}
