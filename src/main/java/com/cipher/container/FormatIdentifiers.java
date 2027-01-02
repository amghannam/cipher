package com.cipher.container;

import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import java.util.Arrays;
import java.util.function.ToIntFunction;

/**
 * Finds the constants that the identifiers in a container represent.
 */
final class FormatIdentifiers {

    private FormatIdentifiers() {
        // Prevents instantiation because the search is stateless.
    }

    /**
     * Finds the constant with an identifier.
     *
     * @param <T>          the type of the constants
     * @param constants    all constants
     * @param identifierOf the function that returns the identifier of a constant
     * @param identifier   the identifier read from a container
     * @param problem      the meaning of an unknown identifier
     * @return the constant
     * @throws ContainerFormatException if the identifier is unknown
     */
    static <T> T find(T[] constants, ToIntFunction<T> identifierOf, int identifier, ContainerProblem problem) {
        return Arrays.stream(constants)
                .filter(constant -> identifierOf.applyAsInt(constant) == identifier)
                .findFirst()
                .orElseThrow(() -> new ContainerFormatException(problem));
    }
}
