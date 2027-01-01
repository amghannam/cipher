package com.cipher.operation;

/**
 * The stages of an operation, in the order in which they can occur.
 */
public enum OperationPhase {

    /**
     * Files and folders are being enumerated. The amount of work is unknown.
     */
    SCANNING("Scanning files"),

    /**
     * The key is being derived from the passphrase. This stage reports no measurable progress.
     */
    DERIVING_KEY("Deriving key"),

    /**
     * File contents are being processed. Progress is measured in bytes.
     */
    PROCESSING("Processing data"),

    /**
     * Completed output is being moved to its destination.
     */
    FINALIZING("Finalizing output");

    private final String displayName;

    OperationPhase(String displayName) {
        this.displayName = displayName;
    }

    /**
     * Returns the name to present to users.
     *
     * @return the phase name
     */
    public String displayName() {
        return displayName;
    }
}
