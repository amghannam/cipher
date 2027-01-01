package com.cipher.ui;

import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertEquals;

class DisplayFormatTest {

    @ParameterizedTest
    @CsvSource({
            "0, 0 bytes",
            "1, 1 byte",
            "1023, '1,023 bytes'",
            "1024, 1.0 KB",
            "26004685, 24.8 MB",
            "9223372036854775807, 8.0 EB"
    })
    void bytesUseBinaryUnits(long bytes, String expected) {
        assertEquals(expected, DisplayFormat.bytes(bytes));
    }

    @ParameterizedTest
    @CsvSource({"PT0.84S, 0.8 s", "PT59.94S, 59.9 s", "PT1M5S, 1 min 05 s", "PT2H3M4S, 2 h 03 min"})
    void durationsUseFittingPrecision(Duration duration, String expected) {
        assertEquals(expected, DisplayFormat.duration(duration));
    }

    @ParameterizedTest
    @CsvSource({"PT0S, 1 s", "PT11S, 11 s", "PT1M5S, 1 min 05 s"})
    void estimatesUseWholeSeconds(Duration duration, String expected) {
        assertEquals(expected, DisplayFormat.estimate(duration));
    }

    @ParameterizedTest
    @CsvSource({"PT30M, 30:00", "PT29M59.2S, 30:00", "PT1M5S, 01:05", "PT0.001S, 00:01", "PT0S, 00:00"})
    void countdownIsRoundedUp(Duration remaining, String expected) {
        assertEquals(expected, DisplayFormat.countdown(remaining));
    }
}
