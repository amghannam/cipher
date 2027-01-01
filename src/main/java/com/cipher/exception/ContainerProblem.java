package com.cipher.exception;

/**
 * Structural reasons for rejecting a container before, or independently of, its cryptographic authentication.
 */
public enum ContainerProblem {

    /**
     * The file does not start with the CIPHER signature.
     */
    NOT_A_CONTAINER("The file is not a CIPHER container."),

    /**
     * The container declares a format version that this release cannot read.
     */
    UNSUPPORTED_VERSION("The container uses a format version that this release does not support."),

    /**
     * The container declares an algorithm or parameter that this release does not accept.
     */
    UNSUPPORTED_ALGORITHM("The container uses security parameters that this release does not support."),

    /**
     * The container ends before its structure is complete.
     */
    TRUNCATED("The container is incomplete."),

    /**
     * The container contains values that violate the format.
     */
    MALFORMED("The container structure is damaged.");

    private final String description;

    ContainerProblem(String description) {
        this.description = description;
    }

    /**
     * Returns a sentence that describes the problem to the user.
     *
     * @return the description, which contains no sensitive values
     */
    public String description() {
        return description;
    }
}
