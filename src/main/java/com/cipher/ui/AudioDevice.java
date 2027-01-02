package com.cipher.ui;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Keeps the audio output ready, so that sounds start without a noticeable delay.
 *
 * <p>The first sound of a process can take most of a second to start, but others start quickly while a line is open.
 * This class therefore holds one line open until the process ends. The line is stopped, because playing silence all the
 * time would look like audio playback to the system and could keep it from going to sleep.
 */
public final class AudioDevice {

    /**
     * The format of everything that is played without a {@link Soundtrack}.
     */
    static final AudioFormat FORMAT = new AudioFormat(44_100, Short.SIZE, 2, true, false);

    private static final Logger LOGGER = LoggerFactory.getLogger(AudioDevice.class);
    private static final int SILENT_FRAMES = 2_205; // 50 milliseconds

    private final LineSource source;
    private final Executor executor;
    private final AtomicBoolean requested = new AtomicBoolean();
    private SourceDataLine line; // Kept, so that the line stays reachable and open.

    /**
     * Creates the device without opening it.
     */
    public AudioDevice() {
        this(() -> AudioSystem.getSourceDataLine(FORMAT), Thread.ofVirtual().name("cipher-sound-device")::start);
    }

    /**
     * Creates a device with replaceable collaborators.
     *
     * @param source   the source of the line to hold open
     * @param executor the executor that opens the line
     */
    AudioDevice(LineSource source, Executor executor) {
        this.source = source;
        this.executor = executor;
    }

    /**
     * Opens the audio output in the background unless this has already happened. If it is unavailable, the next call
     * tries again.
     */
    void keepReady() {
        if (requested.compareAndSet(false, true)) {
            executor.execute(this::open);
        }
    }

    private void open() {
        var silence = new byte[SILENT_FRAMES * FORMAT.getFrameSize()];
        try {
            line = source.get();
            line.open(FORMAT);
            line.start(); // The output only becomes ready when something is played.
            line.write(silence, 0, silence.length);
            line.drain();
            line.stop();
        } catch (LineUnavailableException | IllegalArgumentException e) {
            LOGGER.debug("The audio output is not available ({})", e.getClass().getSimpleName());
            requested.set(false);
        }
    }

    /**
     * Provides an audio line that has not been opened yet.
     */
    @FunctionalInterface
    interface LineSource {

        /**
         * Returns the line.
         *
         * @return the line
         * @throws LineUnavailableException if the system cannot provide a line
         */
        SourceDataLine get() throws LineUnavailableException;
    }
}
