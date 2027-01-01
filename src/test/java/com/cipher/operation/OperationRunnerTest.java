package com.cipher.operation;

import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OperationRunnerTest {

    private static final long TIMEOUT_SECONDS = 10;

    private final BlockingQueue<Runnable> observerTasks = new LinkedBlockingQueue<>();
    private final ActivityHistory history = new ActivityHistory();
    private final OperationRunner runner = new OperationRunner(observerTasks::add, history, Clock.systemUTC());
    private final RecordingObserver observer = new RecordingObserver();

    @AfterEach
    void stopRunner() {
        runner.close();
    }

    @Test
    void successIsReportedAndRecorded() throws InterruptedException {
        runner.submit(task(_ -> new Totals(3, 500)), observer);
        awaitTerminalEvent();

        assertEquals("success", observer.terminalEvent);
        assertEquals(OperationStatus.COMPLETED, latest().status());
        assertEquals(500, latest().completedTotals().orElseThrow().processedBytes());
        assertFalse(runner.isBusy());
    }

    @Test
    void failureIsRecordedWithoutPath() throws InterruptedException {
        runner.submit(task(_ -> {
            throw new FileProcessingException(FileProblem.NOT_FOUND, Path.of("secret-plans.txt"));
        }), observer);
        awaitTerminalEvent();

        assertTrue(observer.terminalEvent.contains("secret-plans.txt"));
        assertEquals(OperationStatus.FAILED, latest().status());
        assertFalse(latest().failure().orElseThrow().contains("secret-plans"));
    }

    @Test
    void cancellationIsReportedAndRecorded() throws InterruptedException {
        runner.submit(task(monitor -> {
            while (true) {
                monitor.cancellation().throwIfCancelled();
                Thread.onSpinWait();
            }
        }), observer);

        runner.cancelActive();
        awaitTerminalEvent();

        assertEquals("cancelled", observer.terminalEvent);
        assertEquals(OperationStatus.CANCELLED, latest().status());
    }

    @Test
    void secondOperationIsRejectedWhileBusy() {
        runner.submit(task(_ -> new Totals(0, 0)), observer);

        assertTrue(runner.isBusy());
        assertThrows(IllegalStateException.class, () -> runner.submit(task(_ -> new Totals(0, 0)), observer));
    }

    private void awaitTerminalEvent() throws InterruptedException {
        while (observer.terminalEvent == null) {
            Runnable next = observerTasks.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            assertTrue(next != null, "No terminal event arrived in time");
            next.run();
        }
    }

    private ActivityRecord latest() {
        return history.records().getFirst();
    }

    private static OperationTask<Totals> task(OperationTask.Work<Totals> work) {
        return new OperationTask<>(OperationType.ENCRYPTION, work);
    }

    private record Totals(int itemCount, long processedBytes) implements OperationOutcome {
    }

    private static final class RecordingObserver implements OperationObserver<Totals> {

        private String terminalEvent;

        @Override
        public void onProgress(ProgressSnapshot progress) {
            // Progress has its own tests.
        }

        @Override
        public void onSuccess(Totals result) {
            terminalEvent = "success";
        }

        @Override
        public void onFailure(FailureDescription failure) {
            terminalEvent = "failure " + failure.path().orElse("");
        }

        @Override
        public void onCancelled() {
            terminalEvent = "cancelled";
        }
    }
}
