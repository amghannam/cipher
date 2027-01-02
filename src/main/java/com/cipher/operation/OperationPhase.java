package com.cipher.operation;

/**
 * The stages of an operation, in the order in which they can occur.
 */
public enum OperationPhase {

    /**
     * Files and folders are being enumerated. The amount of work is unknown.
     */
    SCANNING("Scanning files", false),

    /**
     * The key is being derived from the passphrase. This stage reports no measurable progress.
     */
    DERIVING_KEY("Deriving key", false),

    /**
     * File contents are being processed. Progress is measured in bytes.
     */
    PROCESSING("Processing data", true),

    /**
     * A new container is being read back to confirm that it is intact. Progress is measured in bytes.
     */
    VERIFYING("Verifying the new container", true),

    /**
     * Completed output is being moved to its destination.
     */
    FINALIZING("Finalizing output", false);

    private final String displayName;
    private final boolean measurable;

    OperationPhase(String displayName, boolean measurable) {
        this.displayName = displayName;
        this.measurable = measurable;
    }

    /**
     * Returns the name to present to users.
     *
     * @return the phase name
     */
    public String displayName() {
        return displayName;
    }

    /**
     * Returns whether the progress within this phase is known.
     *
     * @return {@code true} if the phase processes a known number of bytes
     */
    public boolean isMeasurable() {
        return measurable;
    }
}
