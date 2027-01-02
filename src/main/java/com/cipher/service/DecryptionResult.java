package com.cipher.service;

import com.cipher.operation.OperationOutcome;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The result of a successful decryption.
 *
 * @param directory      the new directory that contains the restored items
 * @param onlyItem       the restored file or directory in it, or an empty value if there are several or none
 * @param itemCount      the number of restored files and directories
 * @param processedBytes the combined size of the restored files
 */
public record DecryptionResult(Path directory, Optional<Path> onlyItem, int itemCount, long processedBytes)
        implements OperationOutcome {
}
