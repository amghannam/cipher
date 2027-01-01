package com.cipher.service;

import com.cipher.operation.OperationOutcome;

/**
 * The result of a successful integrity verification.
 *
 * @param itemCount      the number of files and directories in the container
 * @param processedBytes the combined size of the files
 */
public record VerificationResult(int itemCount, long processedBytes) implements OperationOutcome {
}
