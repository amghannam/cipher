package com.cipher.operation;

/**
 * A unit of work that can be submitted to an {@link OperationRunner}.
 *
 * @param <T>  the type of the successful result
 * @param type the kind of operation
 * @param work the work to perform on the background thread
 */
public record OperationTask<T extends OperationOutcome>(OperationType type, Work<T> work) {

    /**
     * The body of an operation.
     *
     * @param <T> the type of the successful result
     */
    @FunctionalInterface
    public interface Work<T> {

        /**
         * Performs the operation.
         *
         * @param monitor the receiver of progress and source of cancellation requests
         * @return the successful result
         */
        T perform(OperationMonitor monitor);
    }
}
