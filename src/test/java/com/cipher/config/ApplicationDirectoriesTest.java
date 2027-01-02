package com.cipher.config;

import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;

class ApplicationDirectoriesTest {

    private static final Path HOME = Path.of("home");

    @Test
    void windowsUsesApplicationDataVariables() {
        var environment = Map.of(
                "APPDATA", absolute("roaming").toString(), "LOCALAPPDATA", absolute("local").toString());

        var directories = ApplicationDirectories.resolve("Windows 11", HOME, environment::get);

        assertEquals(absolute("roaming").resolve("CIPHER"), directories.configuration());
        assertEquals(absolute("local").resolve("CIPHER/logs"), directories.logs());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "relative/folder", "bad\0name"})
    void unusableVariableIsIgnored(String value) {
        var directories = ApplicationDirectories.resolve("Linux", HOME, _ -> value);

        assertEquals(HOME.resolve(".config/cipher"), directories.configuration());
        assertEquals(HOME.resolve(".local/state/cipher/logs"), directories.logs());
    }

    @Test
    void linuxFallsBackToHomeDirectory() {
        var directories = ApplicationDirectories.resolve("Linux", HOME, _ -> null);

        assertEquals(HOME.resolve(".config/cipher"), directories.configuration());
        assertEquals(HOME.resolve(".local/state/cipher/logs"), directories.logs());
    }

    private static Path absolute(String name) {
        return Path.of(name).toAbsolutePath();
    }
}
