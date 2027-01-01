package com.cipher.application;

import java.util.logging.Level;
import java.util.logging.LogRecord;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertEquals;

class CipherLauncherTest {

    @ParameterizedTest
    @CsvSource({
            "Unsupported JavaFX configuration: classes were loaded from 'unnamed module', false",
            "Another warning, true",
            ", true"
    })
    void onlyClassPathWarningIsIgnored(String message, boolean relevant) {
        assertEquals(relevant, CipherLauncher.isRelevant(new LogRecord(Level.WARNING, message)));
    }
}
