package com.cipher;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Saves settings that keep tests silent.
 */
public final class SilentSettings {

    private SilentSettings() {
        // Prevents instantiation because the settings exist only as a file.
    }

    public static void saveTo(Path configurationDirectory) throws IOException {
        saveTo(configurationDirectory, true);
    }

    public static void saveTo(Path configurationDirectory, boolean startupAnimation) throws IOException {
        Files.writeString(configurationDirectory.resolve("settings.json"),
                "{\"startupAnimation\": " + startupAnimation + ", \"sounds\": {\"enabled\": false}}");
    }
}
