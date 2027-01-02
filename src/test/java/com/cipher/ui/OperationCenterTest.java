package com.cipher.ui;

import com.cipher.exception.LeftoverContents;
import com.cipher.exception.LeftoverOutputException;
import com.cipher.exception.OperationCancelledException;
import com.cipher.operation.ActivityHistory;
import com.cipher.operation.LeftoverOutput;
import com.cipher.operation.OperationMonitor;
import com.cipher.operation.OperationRunner;
import com.cipher.operation.OperationStatus;
import com.cipher.operation.OperationTask;
import com.cipher.operation.OperationType;
import com.cipher.service.VerificationResult;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;

class OperationCenterTest {

    private static final Path REMAINING = Path.of("rest.partial");

    private final BlockingQueue<Runnable> interfaceTasks = new LinkedBlockingQueue<>();
    private final OperationRunner runner =
            new OperationRunner(interfaceTasks::add, new ActivityHistory(), Clock.systemUTC());
    private final List<OperationStatus> announced = new ArrayList<>();
    private final List<Optional<LeftoverOutput>> stopped = new ArrayList<>();
    private final OperationCenter operations = new OperationCenter(runner, announced::add);

    @AfterEach
    void stopRunner() {
        runner.close();
    }

    @Test
    void stoppingWithoutOperationEndsAtOnce() {
        operations.stop(stopped::add);

        assertEquals(List.of(Optional.empty()), stopped);
    }

    @Test
    void stoppingWaitsForCleanupAndReportsWhatRemains() throws InterruptedException {
        operations.start(new OperationTask<>(OperationType.DECRYPTION, OperationCenterTest::runUntilCancelled),
                new PaneObserver<>(null, null)); // Nothing is shown anymore while the application exits.

        operations.stop(stopped::add);
        assertEquals(List.of(), stopped);
        while (operations.isBusy()) {
            interfaceTasks.poll(10, TimeUnit.SECONDS).run();
        }

        assertEquals(List.of(Optional.of(new LeftoverOutput(REMAINING, LeftoverContents.DECRYPTED))), stopped);
        assertEquals(List.of(), announced);
    }

    private static VerificationResult runUntilCancelled(OperationMonitor monitor) {
        while (true) {
            try {
                monitor.cancellation().throwIfCancelled();
                Thread.onSpinWait();
            } catch (OperationCancelledException e) {
                e.addSuppressed(new LeftoverOutputException(
                        REMAINING, LeftoverContents.DECRYPTED, new IOException()));
                throw e;
            }
        }
    }
}
