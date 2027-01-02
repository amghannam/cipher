package com.cipher.ui;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertEquals;

class DisplayFormatTest {

    @ParameterizedTest
    @CsvSource({
            "0, 0 bytes",
            "1, 1 byte",
            "1023, '1,023 bytes'",
            "1048575, 1.0 MB",
            "1024, 1.0 KB",
            "26004685, 24.8 MB",
            "9223372036854775807, 8.0 EB"
    })
    void bytesUseBinaryUnits(long bytes, String expected) {
        assertEquals(expected, DisplayFormat.bytes(bytes));
    }

    @ParameterizedTest
    @CsvSource({"0, 0 files", "1, 1 file", "1024, '1,024 files'"})
    void countsUseMatchingNoun(long count, String expected) {
        assertEquals(expected, DisplayFormat.count(count, "file"));
    }

    @ParameterizedTest
    @CsvSource({"0, 0%", "0.999, 99%", "1, 100%"})
    void percentageIsCompleteOnlyAtEnd(double fraction, String expected) {
        assertEquals(expected, DisplayFormat.percentage(fraction));
    }

    @Test
    void missingValueIsMarked() {
        assertEquals("1 byte", DisplayFormat.orUnknown(Optional.of(1L), DisplayFormat::bytes));
        assertEquals(DisplayFormat.UNKNOWN, DisplayFormat.orUnknown(Optional.<Long>empty(), DisplayFormat::bytes));
    }

    @ParameterizedTest
    @CsvSource({
            "PT0.84S, 0.8 s",
            "PT59.94S, 59.9 s",
            "PT59.97S, 1 min 00 s",
            "PT1M5S, 1 min 05 s",
            "PT2H3M4S, 2 h 03 min"
    })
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
