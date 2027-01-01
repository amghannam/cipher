package com.cipher.operation;

/**
 * The operations that appear in the activity history.
 */
public enum OperationType {

    /**
     * Files are packaged into a new container.
     */
    ENCRYPTION("Encryption"),

    /**
     * The contents of a container are restored.
     */
    DECRYPTION("Decryption"),

    /**
     * A container is authenticated without restoring its contents.
     */
    VERIFICATION("Verification");

    private final String displayName;

    OperationType(String displayName) {
        this.displayName = displayName;
    }

    /**
     * Returns the name to present to users.
     *
     * @return the operation name
     */
    public String displayName() {
        return displayName;
    }
}
