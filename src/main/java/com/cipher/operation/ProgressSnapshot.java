package com.cipher.operation;

import java.time.Duration;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * The state of an operation at one moment.
 *
 * <p>Derived values are empty whenever they cannot be calculated reliably, so that no estimate is ever invented.
 *
 * @param phase          the current stage
 * @param processedBytes the number of content bytes processed so far
 * @param totalBytes     the number of content bytes to process, or zero while the amount is unknown
 * @param elapsed        the time spent processing content bytes
 */
public record ProgressSnapshot(OperationPhase phase, long processedBytes, long totalBytes, Duration elapsed) {

    private static final Duration MINIMUM_SAMPLE = Duration.ofSeconds(1);

    /**
     * Returns the completed share of the work.
     *
     * @return a value from 0 to 1, or an empty result if the phase has no measurable progress
     */
    public OptionalDouble fraction() {
        if (phase != OperationPhase.PROCESSING || totalBytes <= 0) {
            return OptionalDouble.empty();
        }

        return OptionalDouble.of(Math.min(1.0, (double) processedBytes / totalBytes));
    }

    /**
     * Returns the average processing rate.
     *
     * @return the rate in bytes per second, or an empty result until at least one second was measured
     */
    public OptionalDouble bytesPerSecond() {
        if (phase != OperationPhase.PROCESSING || processedBytes <= 0 || elapsed.compareTo(MINIMUM_SAMPLE) < 0) {
            return OptionalDouble.empty();
        }

        return OptionalDouble.of(processedBytes / (elapsed.toNanos() / (double) Duration.ofSeconds(1).toNanos()));
    }

    /**
     * Estimates the time until all content bytes are processed, based on the average rate.
     *
     * @return the remaining time, or an empty result if the rate or the amount of work is unknown
     */
    public Optional<Duration> estimatedRemaining() {
        OptionalDouble rate = bytesPerSecond();

        if (rate.isEmpty() || totalBytes <= 0) {
            return Optional.empty();
        }

        return Optional.of(Duration.ofSeconds(Math.round((totalBytes - processedBytes) / rate.getAsDouble())));
    }
}
