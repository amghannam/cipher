package com.cipher.config;

import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;

class ApplicationDirectoriesTest {

    private static final Path HOME = Path.of("home");

    @Test
    void windowsUsesApplicationDataVariables() {
        Map<String, String> environment = Map.of("APPDATA", "roaming", "LOCALAPPDATA", "local");

        ApplicationDirectories directories =
                ApplicationDirectories.resolve("Windows 11", HOME, environment::get);

        assertEquals(Path.of("roaming", "CIPHER"), directories.configuration());
        assertEquals(Path.of("local", "CIPHER", "logs"), directories.logs());
    }

    @Test
    void linuxFallsBackToHomeDirectory() {
        ApplicationDirectories directories = ApplicationDirectories.resolve("Linux", HOME, _ -> null);

        assertEquals(HOME.resolve(".config/cipher"), directories.configuration());
        assertEquals(HOME.resolve(".local/state/cipher/logs"), directories.logs());
    }
}
