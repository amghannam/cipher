package com.cipher.ui;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Properties;

/**
 * The identity of this build, which Maven writes into {@code application.properties}.
 *
 * @param version the application version
 */
public record ApplicationInfo(String version) {

    /**
     * The name of the application.
     */
    public static final String NAME = "CIPHER";

    /**
     * The name as the logo shows it.
     */
    public static final String WORDMARK = String.join(" ", NAME.split(""));

    /**
     * What the application is, as shown below the logo.
     */
    public static final String PURPOSE = "PERSONAL DATA PROTECTION SYSTEM";

    /**
     * What the application promises.
     */
    public static final String TAGLINE = "Your data. Your control.";

    private static final String RESOURCE = "/application.properties";

    /**
     * Loads the identity of this build.
     *
     * @return the identity
     * @throws UncheckedIOException if the build is incomplete
     */
    public static ApplicationInfo load() {
        var properties = new Properties();
        try (var input = ApplicationInfo.class.getResourceAsStream(RESOURCE)) {
            properties.load(input);
        } catch (IOException e) {
            throw new UncheckedIOException("The application properties could not be read", e);
        }

        return new ApplicationInfo(properties.getProperty("application.version"));
    }
}
