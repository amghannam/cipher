package com.cipher.ui;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.SourceDataLine;

/**
 * A sound that stays in step with an animation.
 *
 * <p>An audio device can take most of a second before it plays anything. The sound therefore joins at the position that
 * the animation has reached by then, instead of starting late. The animation controls it from another thread.
 */
final class Soundtrack {

    private static final int BUFFER_MILLIS = 100; // Short, so that the sound soon follows a request to fade out.
    private static final int BLOCK_MILLIS = 10;
    private static final int FADE_MILLIS = 250;
    private static final int MILLIS_PER_SECOND = 1000;

    private final LongSupplier nanoClock;
    private volatile Long startNanos;
    private volatile boolean fadingOut;
    private double volume;

    /**
     * Creates a soundtrack that waits for its animation.
     *
     * @param nanoClock the source of the elapsed time in nanoseconds
     */
    Soundtrack(LongSupplier nanoClock) {
        this.nanoClock = nanoClock;
    }

    /**
     * Marks the beginning of the animation.
     */
    void start() {
        startNanos = nanoClock.getAsLong();
    }

    /**
     * Ends the sound early without cutting it off.
     */
    void fadeOut() {
        fadingOut = true;
    }

    /**
     * Returns the size of the buffer that a line for this sound should have.
     *
     * @param format the format of the sound
     * @return the size in bytes
     */
    static int bufferSize(AudioFormat format) {
        return byteCount(format, BUFFER_MILLIS);
    }

    /**
     * Plays the sound until it ends or has faded out. This blocks the current thread.
     *
     * @param audio the sound, whose samples have 16 bits in little-endian order
     * @param line  the running line, which is open in the format of the sound
     * @throws IOException if the sound cannot be read or the animation has already outlasted it
     */
    void play(AudioInputStream audio, SourceDataLine line) throws IOException {
        long writtenFrames = awaitAnimationAndDevice(line);
        if (fadingOut) {
            return;
        }

        AudioFormat format = audio.getFormat();
        audio.skipNBytes(format.getFrameSize() * nextFrame(line, writtenFrames));
        var block = new byte[byteCount(format, BLOCK_MILLIS)];
        int length = audio.readNBytes(block, 0, block.length);
        while (length > 0 && !(fadingOut && volume == 0)) {
            adjustVolume(ByteBuffer.wrap(block, 0, length), format);
            line.write(block, 0, length);
            length = audio.readNBytes(block, 0, block.length);
        }
    }

    /**
     * Plays silence until the animation has started and the device is running.
     *
     * @return the number of silent frames
     */
    private long awaitAnimationAndDevice(SourceDataLine line) {
        var silence = new byte[byteCount(line.getFormat(), BLOCK_MILLIS)];
        long writtenFrames = 0;
        while (!fadingOut && (startNanos == null || line.getLongFramePosition() == 0)) {
            writtenFrames += line.write(silence, 0, silence.length) / line.getFormat().getFrameSize();
        }

        return writtenFrames;
    }

    /**
     * Returns the frame that belongs to the moment in which the next written frame becomes audible.
     */
    private long nextFrame(SourceDataLine line, long writtenFrames) {
        double elapsedSeconds = (double) (nanoClock.getAsLong() - startNanos) / TimeUnit.SECONDS.toNanos(1);
        long bufferedFrames = writtenFrames - line.getLongFramePosition();
        return Math.round(elapsedSeconds * line.getFormat().getFrameRate()) + bufferedFrames;
    }

    /**
     * Fades in at first, because the sound may join in the middle, and fades out on request.
     */
    private void adjustVolume(ByteBuffer samples, AudioFormat format) {
        samples.order(ByteOrder.LITTLE_ENDIAN);
        double step = (fadingOut ? -1.0 : 1.0) * Short.BYTES / byteCount(format, FADE_MILLIS);
        for (int i = 0; i < samples.limit(); i += Short.BYTES) {
            volume = Math.clamp(volume + step, 0, 1);
            samples.putShort(i, (short) Math.round(samples.getShort(i) * volume));
        }
    }

    private static int byteCount(AudioFormat format, int millis) {
        return (int) (format.getFrameRate() * millis / MILLIS_PER_SECOND) * format.getFrameSize();
    }
}
