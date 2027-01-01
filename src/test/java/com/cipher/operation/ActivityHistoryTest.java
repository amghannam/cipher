package com.cipher.operation;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ActivityHistoryTest {

    private final ActivityHistory history = new ActivityHistory();

    @Test
    void newerStateReplacesEarlierStateOfSameOperation() {
        ActivityRecord pending = record(1);
        history.store(pending);
        history.store(pending.started(Instant.EPOCH));

        assertEquals(1, history.records().size());
        assertEquals(OperationStatus.IN_PROGRESS, history.records().getFirst().status());
    }

    @Test
    void clearingKeepsRunningOperation() {
        ActivityRecord finished = record(1).started(Instant.EPOCH).cancelled(Instant.EPOCH);
        ActivityRecord running = record(2).started(Instant.EPOCH);
        history.store(finished);
        history.store(running);

        history.clearFinished();

        assertEquals(List.of(running), history.records());
    }

    private static ActivityRecord record(long id) {
        return ActivityRecord.pending(id, OperationType.ENCRYPTION, Instant.EPOCH);
    }
}
