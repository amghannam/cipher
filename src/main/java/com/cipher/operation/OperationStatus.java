package com.cipher.operation;

/**
 * The life cycle states of an operation.
 */
public enum OperationStatus {

    /**
     * The operation was accepted but has not started.
     */
    PENDING("Pending"),

    /**
     * The operation is running.
     */
    IN_PROGRESS("In progress"),

    /**
     * The operation finished successfully.
     */
    COMPLETED("Completed"),

    /**
     * The operation stopped because of a failure.
     */
    FAILED("Failed"),

    /**
     * The operation stopped because the user cancelled it.
     */
    CANCELLED("Cancelled");

    private final String displayName;

    OperationStatus(String displayName) {
        this.displayName = displayName;
    }

    /**
     * Returns the name to present to users.
     *
     * @return the status name
     */
    public String displayName() {
        return displayName;
    }

    /**
     * Returns whether no further transitions are possible.
     *
     * @return {@code true} for completed, failed, and cancelled operations
     */
    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED;
    }

    /**
     * Returns whether an operation in this state can move directly to another state.
     *
     * @param next the requested state
     * @return {@code true} if the transition is valid
     */
    public boolean canTransitionTo(OperationStatus next) {
        return switch (this) {
            case PENDING -> next == IN_PROGRESS;
            case IN_PROGRESS -> next.isTerminal();
            case COMPLETED, FAILED, CANCELLED -> false;
        };
    }
}
