package com.cipher.crypto;

/**
 * The PBKDF2 iteration counts that CIPHER uses for new containers and accepts from existing ones.
 *
 * <p>Iteration counts in a container header are untrusted until the payload authenticates. The lower bound keeps weakly
 * protected containers from being accepted silently, and the upper bound keeps a crafted header from occupying the
 * processor indefinitely.
 *
 * @param minimumIterations   the lowest accepted iteration count
 * @param preferredIterations the iteration count for new containers
 * @param maximumIterations   the highest accepted iteration count
 */
public record KeyDerivationPolicy(int minimumIterations, int preferredIterations, int maximumIterations) {

    private static final int OWASP_RECOMMENDED_ITERATIONS = 600_000;
    private static final int PREFERRED_ITERATIONS = 1_000_000;
    private static final int MAXIMUM_ITERATIONS = 10_000_000;

    /**
     * Creates a policy.
     *
     * @throws IllegalArgumentException if the values are not positive and in ascending order
     */
    public KeyDerivationPolicy {
        boolean ordered = minimumIterations <= preferredIterations && preferredIterations <= maximumIterations;
        if (minimumIterations <= 0 || !ordered) {
            throw new IllegalArgumentException("Iteration counts must be positive and in ascending order");
        }
    }

    /**
     * Returns the policy for production use.
     *
     * <p>The lower bound is the OWASP recommendation for PBKDF2-HMAC-SHA256. New containers use a higher count.
     *
     * @return the standard policy
     */
    public static KeyDerivationPolicy standard() {
        return new KeyDerivationPolicy(OWASP_RECOMMENDED_ITERATIONS, PREFERRED_ITERATIONS, MAXIMUM_ITERATIONS);
    }

    /**
     * Returns whether an iteration count from a container header is acceptable.
     *
     * @param iterations the declared iteration count
     * @return {@code true} if the count lies within the accepted range
     */
    public boolean accepts(long iterations) {
        return iterations >= minimumIterations && iterations <= maximumIterations;
    }
}
