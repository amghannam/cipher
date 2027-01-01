package com.cipher.service;

import com.cipher.container.ContainerHeader;
import com.cipher.exception.ContainerProblem;

import java.nio.file.Path;
import java.util.Optional;

/**
 * The publicly visible facts about a container.
 *
 * <p>A structurally valid container is well formed but not necessarily authentic. Only a verification with the
 * passphrase can show that.
 *
 * @param file              the inspected file
 * @param size              the size of the file in bytes
 * @param publicHeader      the header, or {@code null} if the structure is invalid or unsupported
 * @param structuralProblem the reason for rejecting the structure, or {@code null} if it is valid
 */
public record ContainerInspection(
        Path file, long size, ContainerHeader publicHeader, ContainerProblem structuralProblem) {

    /**
     * Returns the public header.
     *
     * @return the header, or an empty result if the structure is invalid or unsupported
     */
    public Optional<ContainerHeader> header() {
        return Optional.ofNullable(publicHeader);
    }

    /**
     * Returns the structural problem.
     *
     * @return the problem, or an empty result if the structure is valid
     */
    public Optional<ContainerProblem> problem() {
        return Optional.ofNullable(structuralProblem);
    }
}
