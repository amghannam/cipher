package com.cipher.ui;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

/**
 * The identity of this build, which Maven writes into {@code application.properties}.
 *
 * @param version the application version
 */
public record ApplicationInfo(String version) {

    private static final String RESOURCE = "/application.properties";

    /**
     * Loads the identity of this build.
     *
     * @return the identity
     * @throws UncheckedIOException if the build is incomplete
     */
    public static ApplicationInfo load() {
        Properties properties = new Properties();
        try (InputStream input = ApplicationInfo.class.getResourceAsStream(RESOURCE)) {
            properties.load(input);
        } catch (IOException e) {
            throw new UncheckedIOException("The application properties could not be read", e);
        }

        return new ApplicationInfo(properties.getProperty("application.version"));
    }
}
