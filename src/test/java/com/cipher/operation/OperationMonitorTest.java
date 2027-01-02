package com.cipher.operation;

import com.cipher.exception.OperationCancelledException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OperationMonitorTest {

    private final CancellationToken cancellation = new CancellationToken();
    private final List<ProgressSnapshot> reports = new ArrayList<>();
    private long now;
    private final OperationMonitor monitor = new OperationMonitor(cancellation, reports::add, () -> now);

    @Test
    void limitsReportRateButAlwaysReportsCompletion() {
        monitor.enterPhase(OperationPhase.PROCESSING, 100);
        monitor.advance(10);
        now += Duration.ofMillis(200).toNanos();
        monitor.advance(10);
        monitor.advance(10);
        monitor.advance(70);

        assertEquals(List.of(0L, 20L, 100L), reports.stream().map(ProgressSnapshot::processedBytes).toList());
    }

    @Test
    void cancellationStopsNextStep() {
        monitor.enterPhase(OperationPhase.PROCESSING, 100);
        cancellation.cancel();

        assertThrows(OperationCancelledException.class, () -> monitor.advance(1));
        assertThrows(OperationCancelledException.class, () -> monitor.enterPhase(OperationPhase.FINALIZING));
    }
}
