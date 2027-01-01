package com.cipher.exception;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Signals that a filesystem condition prevented an operation from completing.
 *
 * <p>The message describes the problem without naming the affected path. The path is available separately for display
 * in the running application and must not be written to persistent logs.
 */
public final class FileProcessingException extends CipherException {

    private final FileProblem problem;
    private final transient Path path;

    /**
     * Creates an exception for a problem that CIPHER detected itself.
     *
     * @param problem the filesystem problem
     * @param path    the affected file or folder
     */
    public FileProcessingException(FileProblem problem, Path path) {
        super(Objects.requireNonNull(problem).description());
        this.problem = problem;
        this.path = Objects.requireNonNull(path);
    }

    /**
     * Creates an exception for a failure that the filesystem reported.
     *
     * @param failure the failure reported by the filesystem
     * @param path    the affected file or folder
     */
    public FileProcessingException(IOException failure, Path path) {
        this(FileProblem.classify(failure), path, failure);
    }

    /**
     * Creates an exception for a filesystem failure whose problem is already known.
     *
     * @param problem the filesystem problem
     * @param path    the affected file or folder
     * @param failure the failure reported by the filesystem
     */
    public FileProcessingException(FileProblem problem, Path path, IOException failure) {
        super(Objects.requireNonNull(problem).description(), failure);
        this.problem = problem;
        this.path = Objects.requireNonNull(path);
    }

    /**
     * Returns the filesystem problem.
     *
     * @return the problem
     */
    public FileProblem problem() {
        return problem;
    }

    /**
     * Returns the affected file or folder, for display only.
     *
     * @return the path
     */
    public Path path() {
        return path;
    }
}
