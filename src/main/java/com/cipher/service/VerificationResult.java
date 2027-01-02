package com.cipher.service;

import com.cipher.container.Manifest;
import com.cipher.operation.OperationOutcome;

/**
 * The result of a successful integrity verification.
 *
 * @param contents the authenticated list of everything in the container
 */
public record VerificationResult(Manifest contents) implements OperationOutcome {

    @Override
    public int itemCount() {
        return contents.entries().size();
    }

    @Override
    public long processedBytes() {
        return contents.totalSize();
    }
}
