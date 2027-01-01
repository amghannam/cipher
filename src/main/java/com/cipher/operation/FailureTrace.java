package com.cipher.operation;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders failures for the persistent log without their messages.
 *
 * <p>Messages of filesystem exceptions contain paths, so only exception types and the code locations that raised them
 * are recorded.
 */
public final class FailureTrace {

    private static final int MAXIMUM_CAUSES = 5;

    private FailureTrace() {
        // Prevents instantiation because rendering is stateless.
    }

    /**
     * Renders a failure and its causes.
     *
     * @param failure the failure
     * @return the exception types with their origins, from the outermost to the innermost
     */
    public static String of(Throwable failure) {
        List<String> parts = new ArrayList<>();
        Throwable current = failure;
        while (current != null && parts.size() < MAXIMUM_CAUSES) {
            StackTraceElement[] frames = current.getStackTrace();
            String origin = frames.length == 0 ? "unknown origin" : frames[0].toString();
            parts.add(current.getClass().getName() + " at " + origin);
            current = current.getCause();
        }

        return String.join(", caused by ", parts);
    }
}
