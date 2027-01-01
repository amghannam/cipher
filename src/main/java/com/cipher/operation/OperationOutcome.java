package com.cipher.operation;

/**
 * The totals that every successful operation reports.
 */
public interface OperationOutcome {

    /**
     * Returns the number of processed files and directories.
     *
     * @return the item count
     */
    int itemCount();

    /**
     * Returns the number of processed content bytes.
     *
     * @return the combined file size
     */
    long processedBytes();
}
