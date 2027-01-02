package com.cipher.service;

import com.cipher.operation.OperationOutcome;
import java.nio.file.Path;

/**
 * The result of a successful encryption.
 *
 * @param container      the new container
 * @param itemCount      the number of stored files and directories
 * @param processedBytes the combined size of the stored files
 * @param skippedLinks   the number of links and special files that were left out
 * @param verified       whether the container was read back and found intact
 */
public record EncryptionResult(
        Path container, int itemCount, long processedBytes, int skippedLinks, boolean verified)
        implements OperationOutcome {
}
