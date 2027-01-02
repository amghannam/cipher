package com.cipher.operation;

import com.cipher.exception.OperationCancelledException;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Connects running engine code to its observer by carrying progress outward and cancellation inward.
 *
 * <p>Progress within a phase is reported at a limited rate so that fast operations do not flood the user interface.
 * Except for the cancellation token, a monitor must only be used by the thread that runs the operation.
 */
public final class OperationMonitor {

    private static final long REPORT_INTERVAL_NANOS = Duration.ofMillis(80).toNanos();

    private final CancellationToken cancellation;
    private final Consumer<ProgressSnapshot> listener;
    private final LongSupplier nanoClock;
    private OperationPhase phase = OperationPhase.SCANNING;
    private long phaseStart;
    private long lastReport;
    private long processedBytes;
    private long totalBytes;

    /**
     * Creates a monitor that measures time with the system clock.
     *
     * @param cancellation the signal to observe
     * @param listener     the receiver of progress, which is called on the thread of the operation
     */
    public OperationMonitor(CancellationToken cancellation, Consumer<ProgressSnapshot> listener) {
        this(cancellation, listener, System::nanoTime);
    }

    /**
     * Creates a monitor with an explicit time source.
     *
     * @param cancellation the signal to observe
     * @param listener     the receiver of progress
     * @param nanoClock    a monotonic clock in nanoseconds
     */
    OperationMonitor(
            CancellationToken cancellation, Consumer<ProgressSnapshot> listener, LongSupplier nanoClock) {
        this.cancellation = cancellation;
        this.listener = listener;
        this.nanoClock = nanoClock;
    }

    /**
     * Starts a phase without measurable progress.
     *
     * @param newPhase the phase to enter
     * @throws OperationCancelledException if cancellation was requested
     */
    public void enterPhase(OperationPhase newPhase) {
        cancellation.throwIfCancelled();
        phase = newPhase;
        phaseStart = nanoClock.getAsLong();
        report(phaseStart);
    }

    /**
     * Starts a phase with measurable progress.
     *
     * @param newPhase      the phase to enter
     * @param expectedBytes the number of content bytes that will be processed
     * @throws OperationCancelledException if cancellation was requested
     */
    public void enterPhase(OperationPhase newPhase, long expectedBytes) {
        processedBytes = 0;
        totalBytes = expectedBytes;
        enterPhase(newPhase);
    }

    /**
     * Records processed content bytes.
     *
     * @param byteCount the number of bytes processed since the previous call
     * @throws OperationCancelledException if cancellation was requested
     */
    public void advance(long byteCount) {
        cancellation.throwIfCancelled();
        processedBytes += byteCount;
        long now = nanoClock.getAsLong();

        if (processedBytes >= totalBytes || now - lastReport >= REPORT_INTERVAL_NANOS) {
            report(now);
        }
    }

    /**
     * Returns the cancellation signal for steps that report no progress of their own.
     *
     * @return the signal
     */
    public CancellationToken cancellation() {
        return cancellation;
    }

    private void report(long now) {
        lastReport = now;
        listener.accept(new ProgressSnapshot(phase, processedBytes, totalBytes, Duration.ofNanos(now - phaseStart)));
    }
}
