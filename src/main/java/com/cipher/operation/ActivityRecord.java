package com.cipher.operation;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * An immutable history entry. It contains no filenames, paths, or secrets.
 *
 * @param id             the identity of the operation within the session
 * @param type           the kind of operation
 * @param startedAt      the time at which the operation was submitted
 * @param status         the current state
 * @param duration       the time from submission to the last recorded transition
 * @param totals         the processed totals, or {@code null} unless the operation completed
 * @param failureSummary the sanitized failure description, or {@code null} unless the operation failed
 */
public record ActivityRecord(
        long id,
        OperationType type,
        Instant startedAt,
        OperationStatus status,
        Duration duration,
        Totals totals,
        String failureSummary) {

    /**
     * The processed totals of a completed operation.
     *
     * @param itemCount      the number of files and directories
     * @param processedBytes the number of content bytes
     */
    public record Totals(int itemCount, long processedBytes) {
    }

    /**
     * Returns the processed totals.
     *
     * @return the totals, or an empty result unless the operation completed
     */
    public Optional<Totals> completedTotals() {
        return Optional.ofNullable(totals);
    }

    /**
     * Returns the sanitized failure description.
     *
     * @return the description, or an empty result unless the operation failed
     */
    public Optional<String> failure() {
        return Optional.ofNullable(failureSummary);
    }

    /**
     * Creates an entry for an operation that was just submitted.
     *
     * @param id        the identity of the operation within the session
     * @param type      the kind of operation
     * @param startedAt the submission time
     * @return the pending entry
     */
    static ActivityRecord pending(long id, OperationType type, Instant startedAt) {
        return new ActivityRecord(id, type, startedAt, OperationStatus.PENDING, Duration.ZERO, null, null);
    }

    /**
     * Returns this entry after its operation started running.
     *
     * @param now the current time
     * @return the updated entry
     */
    ActivityRecord started(Instant now) {
        return transition(OperationStatus.IN_PROGRESS, now, null, null);
    }

    /**
     * Returns this entry after its operation completed.
     *
     * @param now     the current time
     * @param outcome the processed totals
     * @return the updated entry
     */
    ActivityRecord completed(Instant now, OperationOutcome outcome) {
        var processed = new Totals(outcome.itemCount(), outcome.processedBytes());
        return transition(OperationStatus.COMPLETED, now, processed, null);
    }

    /**
     * Returns this entry after its operation failed.
     *
     * @param now     the current time
     * @param summary the sanitized failure description
     * @return the updated entry
     */
    ActivityRecord failed(Instant now, String summary) {
        return transition(OperationStatus.FAILED, now, null, Objects.requireNonNull(summary));
    }

    /**
     * Returns this entry after its operation was cancelled.
     *
     * @param now the current time
     * @return the updated entry
     */
    ActivityRecord cancelled(Instant now) {
        return transition(OperationStatus.CANCELLED, now, null, null);
    }

    private ActivityRecord transition(OperationStatus next, Instant now, Totals newTotals, String newFailure) {
        if (!status.canTransitionTo(next)) {
            throw new IllegalStateException("An operation cannot change from " + status + " to " + next);
        }

        var elapsed = Duration.between(startedAt, now);
        var newDuration = elapsed.isNegative() ? Duration.ZERO : elapsed; // The system clock can be set back.
        return new ActivityRecord(id, type, startedAt, next, newDuration, newTotals, newFailure);
    }
}
