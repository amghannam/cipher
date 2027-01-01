package com.cipher.application;

import com.cipher.config.ApplicationDirectories;
import javafx.application.Application;

import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * The entry point of CIPHER.
 *
 * <p>The log directory must be known before the first logger is created, so this class prepares it and holds no logger
 * itself.
 */
public final class CipherLauncher {

    private static final String LOG_DIRECTORY_PROPERTY = "cipher.log.directory";
    private static final String CLASS_PATH_WARNING = "Unsupported JavaFX configuration";
    private static final Logger JAVAFX_LOGGER = Logger.getLogger("javafx"); // Unreferenced loggers lose their filter.

    private CipherLauncher() {
        // Prevents instantiation because the class only contains the entry point.
    }

    /**
     * Starts the application.
     *
     * @param arguments an optional path of a container to open
     */
    public static void main(String[] arguments) {
        System.setProperty(LOG_DIRECTORY_PROPERTY, ApplicationDirectories.forCurrentUser().logs().toString());
        JAVAFX_LOGGER.setFilter(CipherLauncher::isRelevant);
        Application.launch(CipherApplication.class, arguments);
    }

    /**
     * Ignores the note that JavaFX was started from the class path, which is expected in a development environment. The
     * distribution contains JavaFX as modules.
     *
     * @param message a message from JavaFX
     * @return {@code true} if the message should be shown
     */
    static boolean isRelevant(LogRecord message) {
        return message.getMessage() == null || !message.getMessage().startsWith(CLASS_PATH_WARNING);
    }
}
