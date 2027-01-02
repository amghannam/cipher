package com.cipher.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsStoreTest {

    @TempDir
    private Path directory;

    @Test
    void savedSettingsAreRestored() {
        var settings = new Settings("C:\\Vault \"A\"", "", false, false,
                new Settings.Sounds(true, false, true, false),
                new Settings.Confirmations(false, true));
        var nested = directory.resolve("not/yet/created");

        new SettingsStore(nested).save(settings);

        assertEquals(settings, new SettingsStore(nested).load());
    }

    @Test
    void missingFileYieldsDefaults() {
        assertEquals(Settings.defaults(), new SettingsStore(directory).load());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not json", "[]", "null", "{\"sounds\": 5, \"encryptionDirectory\": null}", "{"})
    void unusableFileYieldsDefaults(String contents) throws IOException {
        Files.writeString(directory.resolve("settings.json"), contents);

        assertEquals(Settings.defaults(), new SettingsStore(directory).load());
    }

    @Test
    void partialFileIsCompletedWithDefaults() throws IOException {
        Files.writeString(directory.resolve("settings.json"),
                "{\"sounds\": {\"enabled\": false, \"failure\": \"yes\"}, \"unknown\": 1}");

        var settings = new SettingsStore(directory).load();

        assertFalse(settings.sounds().enabled());
        assertTrue(settings.sounds().failure());
        assertTrue(settings.startupAnimation());
        assertEquals(Settings.defaults().confirmations(), settings.confirmations());
    }
}
