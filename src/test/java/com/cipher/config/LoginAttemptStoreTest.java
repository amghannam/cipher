package com.cipher.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;

class LoginAttemptStoreTest {

    private static final LoginAttempts ATTEMPTS = new LoginAttempts(2, 1_798_804_800_000L);

    @TempDir
    private Path directory;

    @Test
    void savedAttemptsAreRestored() {
        new LoginAttemptStore(directory.resolve("new")).save(ATTEMPTS);

        assertEquals(ATTEMPTS, new LoginAttemptStore(directory.resolve("new")).load());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not json", "[]", "null", "{}", "{\"failures\": \"many\"}", "{"})
    void unusableFileCountsAsNoAttempts(String contents) throws IOException {
        Files.writeString(directory.resolve("login.json"), contents);

        assertEquals(LoginAttempts.NONE, new LoginAttemptStore(directory).load());
    }

    @Test
    void attemptsAreRememberedIfFileCannotBeWritten() throws IOException {
        Path blocked = Files.createFile(directory.resolve("file"));
        LoginAttemptStore store = new LoginAttemptStore(blocked);

        store.save(ATTEMPTS);

        assertEquals(ATTEMPTS, store.load());
    }
}
