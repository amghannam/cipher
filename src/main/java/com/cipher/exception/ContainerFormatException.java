package com.cipher.exception;

import java.util.Objects;

/**
 * Signals that a container violates the format or uses a feature that this release does not support.
 */
public final class ContainerFormatException extends CipherException {

    private final ContainerProblem problem;

    /**
     * Creates an exception for a structural problem.
     *
     * @param problem the reason for rejecting the container
     */
    public ContainerFormatException(ContainerProblem problem) {
        super(Objects.requireNonNull(problem).description());
        this.problem = problem;
    }

    /**
     * Returns the reason for rejecting the container.
     *
     * @return the structural problem
     */
    public ContainerProblem problem() {
        return problem;
    }
}
