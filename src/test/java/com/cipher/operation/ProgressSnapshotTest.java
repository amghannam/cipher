package com.cipher.operation;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressSnapshotTest {

    @Test
    void derivesFractionRateAndRemainingTime() {
        ProgressSnapshot progress = processing(250, 1_000, Duration.ofSeconds(5));

        assertEquals(0.25, progress.fraction().orElseThrow());
        assertEquals(50.0, progress.bytesPerSecond().orElseThrow());
        assertEquals(Optional.of(Duration.ofSeconds(15)), progress.estimatedRemaining());
    }

    @Test
    void offersNoEstimateBeforeEnoughTimeWasMeasured() {
        ProgressSnapshot progress = processing(250, 1_000, Duration.ofMillis(999));

        assertTrue(progress.bytesPerSecond().isEmpty());
        assertTrue(progress.estimatedRemaining().isEmpty());
    }

    @Test
    void unknownAmountOfWorkHasNoFraction() {
        ProgressSnapshot scanning = new ProgressSnapshot(OperationPhase.SCANNING, 0, 0, Duration.ofSeconds(5));

        assertTrue(scanning.fraction().isEmpty());
        assertTrue(scanning.estimatedRemaining().isEmpty());
    }

    private static ProgressSnapshot processing(long processed, long total, Duration elapsed) {
        return new ProgressSnapshot(OperationPhase.PROCESSING, processed, total, elapsed);
    }
}
