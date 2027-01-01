package com.cipher.service;

import com.cipher.operation.OperationOutcome;

import java.nio.file.Path;

/**
 * The result of a successful decryption.
 *
 * @param directory      the new directory that contains the restored items
 * @param itemCount      the number of restored files and directories
 * @param processedBytes the combined size of the restored files
 */
public record DecryptionResult(Path directory, int itemCount, long processedBytes) implements OperationOutcome {
}
