package com.cipher.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertEquals;

class FilenamePartsTest {

    @ParameterizedTest
    @CsvSource({"Report.pdf, Report, .pdf", "Report.final.pdf, Report.final, .pdf", "Report, Report, ''",
            ".profile, .profile, ''", "Report., Report, ."})
    void lastDotSeparatesExtension(String filename, String stem, String extension) {
        assertEquals(new FilenameParts(stem, extension), FilenameParts.of(filename));
    }
}
