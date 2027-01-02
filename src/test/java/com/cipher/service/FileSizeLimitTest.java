package com.cipher.service;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileSizeLimitTest {

    private static final long FOUR_GIGABYTES = 4L << 30;

    @ParameterizedTest
    @ValueSource(strings = {"FAT32", "FAT", "vfat", "msdos"})
    void filesOfFourGigabytesDoNotFitOnFat(String filesystem) {
        assertTrue(FileSizeLimit.isExceeded(filesystem, FOUR_GIGABYTES));
        assertFalse(FileSizeLimit.isExceeded(filesystem, FOUR_GIGABYTES - 1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"NTFS", "exFAT", "ReFS", "ext4", "apfs", ""})
    void otherFilesystemsAreNotLimited(String filesystem) {
        assertFalse(FileSizeLimit.isExceeded(filesystem, Long.MAX_VALUE));
    }

    @Test
    void smallFilesAreAlwaysAccepted(@TempDir Path directory) {
        assertDoesNotThrow(() -> FileSizeLimit.require(directory, 1));
    }
}
