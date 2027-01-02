package com.cipher.ui;

import com.cipher.config.Settings;
import com.cipher.config.SettingsStore;
import com.cipher.exception.FileProcessingException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SettingsModelTest {

    @TempDir
    private Path directory;

    @Test
    void failedSaveIsRepeated() throws Exception {
        Path folder = Files.createFile(directory.resolve("settings")); // A file blocks the folder.
        var store = new SettingsStore(folder);
        var model = new SettingsModel(store);
        Settings defaults = Settings.defaults();
        var changed = new Settings("", "", false, false, defaults.sounds(), defaults.confirmations());

        assertThrows(FileProcessingException.class, () -> model.update(changed));
        assertThrows(FileProcessingException.class, () -> model.update(changed));

        Files.delete(folder);
        model.update(changed);

        assertEquals(changed, store.load());
    }
}
