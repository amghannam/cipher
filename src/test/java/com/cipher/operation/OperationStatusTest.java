package com.cipher.operation;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OperationStatusTest {

    private static final Instant START = Instant.parse("2027-01-01T10:00:00Z");

    @ParameterizedTest
    @CsvSource({
            "PENDING, IN_PROGRESS, true",
            "PENDING, COMPLETED, false",
            "IN_PROGRESS, COMPLETED, true",
            "IN_PROGRESS, FAILED, true",
            "IN_PROGRESS, CANCELLED, true",
            "IN_PROGRESS, PENDING, false",
            "COMPLETED, IN_PROGRESS, false",
            "FAILED, COMPLETED, false",
            "CANCELLED, IN_PROGRESS, false"
    })
    void transitionsFollowLifeCycle(OperationStatus from, OperationStatus to, boolean allowed) {
        assertEquals(allowed, from.canTransitionTo(to));
    }

    @Test
    void recordMeasuresDurationAcrossTransitions() {
        var pending = ActivityRecord.pending(1, OperationType.ENCRYPTION, START);

        ActivityRecord cancelled = pending.started(START.plusSeconds(1)).cancelled(START.plusSeconds(5));

        assertEquals(Duration.ofSeconds(5), cancelled.duration());
        assertEquals(OperationStatus.CANCELLED, cancelled.status());
    }

    @Test
    void durationIsNeverNegative() {
        var pending = ActivityRecord.pending(1, OperationType.ENCRYPTION, START);

        ActivityRecord running = pending.started(START.minusSeconds(60));

        assertEquals(Duration.ZERO, running.duration());
    }

    @Test
    void recordRejectsInvalidTransition() {
        var pending = ActivityRecord.pending(1, OperationType.ENCRYPTION, START);

        assertThrows(IllegalStateException.class, () -> pending.cancelled(START));
    }
}
