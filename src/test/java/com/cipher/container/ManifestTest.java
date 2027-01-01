package com.cipher.container;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.cipher.container.ContainerFixtures.directory;
import static com.cipher.container.ContainerFixtures.file;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ManifestTest {

    @Test
    void totalSizeSumsAllFiles() {
        Manifest manifest = new Manifest(List.of(directory("d"), file("d/a", 3), file("b", 4)));

        assertEquals(7, manifest.totalSize());
    }

    @Test
    void pathsThatDifferOnlyByCaseAreRejected() {
        assertRejected(file("Report.txt", 1), file("REPORT.TXT", 1));
    }

    @Test
    void distinctNamesWithEqualLanguageFoldingAreAccepted() {
        assertDoesNotThrow(() -> new Manifest(List.of(file("stra\u00DFe", 1), file("STRASSE", 1))));
    }

    @Test
    void entryWithoutParentDirectoryIsRejected() {
        assertRejected(file("missing/a", 1));
    }

    @Test
    void entryBelowFileIsRejected() {
        assertRejected(file("a", 1), file("a/b", 1));
    }

    @Test
    void overflowingTotalSizeIsRejected() {
        assertRejected(file("a", Long.MAX_VALUE), file("b", 1));
    }

    private static void assertRejected(ManifestEntry... entries) {
        List<ManifestEntry> entryList = List.of(entries);
        assertThrows(IllegalArgumentException.class, () -> new Manifest(entryList));
    }
}
