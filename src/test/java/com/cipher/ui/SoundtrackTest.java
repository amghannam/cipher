package com.cipher.ui;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.SourceDataLine;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundtrackTest {

    private static final AudioFormat FORMAT = new AudioFormat(1000, 16, 1, true, false); // One frame per millisecond.
    private static final int SOUND_MILLIS = 5000;
    private static final int STARTUP_DELAY_MILLIS = 800;
    private static final int BUFFER_MILLIS = 100;
    private static final int FADE_MILLIS = 250;

    private final AtomicLong clock = new AtomicLong();
    private final Soundtrack soundtrack = new Soundtrack(clock::get);
    private final ByteArrayOutputStream played = new ByteArrayOutputStream();
    private int fadeOutMillis = Integer.MAX_VALUE;

    @Test
    void soundJoinsAnimationWhenDeviceIsReady() throws IOException {
        soundtrack.start();

        ShortBuffer samples = play(risingSamples());

        // Every sample holds its position in the sound, which must be the time at which the device plays it.
        int fadedIn = 2 * BUFFER_MILLIS + FADE_MILLIS;
        assertEquals(STARTUP_DELAY_MILLIS + fadedIn, samples.get(fadedIn));
        assertEquals(SOUND_MILLIS - STARTUP_DELAY_MILLIS, samples.limit());
        assertEquals(SOUND_MILLIS - 1, samples.get(samples.limit() - 1));
    }

    @Test
    void skippedSoundFadesOut() throws IOException {
        soundtrack.start();
        fadeOutMillis = 2000;
        int lastLoudSample = fadeOutMillis - STARTUP_DELAY_MILLIS + BUFFER_MILLIS;

        ShortBuffer samples = play(risingSamples());

        assertEquals(lastLoudSample + FADE_MILLIS, samples.limit(), 20);
        assertTrue(samples.get(lastLoudSample + FADE_MILLIS / 2) < samples.get(lastLoudSample - 1));
        assertEquals(0, samples.get(samples.limit() - 1));
    }

    @Test
    void skippingBeforeDeviceIsReadyPlaysOnlySilence() throws IOException {
        soundtrack.start();
        fadeOutMillis = 0;

        ShortBuffer samples = play(risingSamples());

        assertTrue(samples.limit() < BUFFER_MILLIS);
        assertEquals(0, samples.get(samples.limit() - 1));
    }

    private ShortBuffer play(byte[] sound) throws IOException {
        soundtrack.play(new AudioInputStream(new ByteArrayInputStream(sound), FORMAT, SOUND_MILLIS), slowLine());
        return ByteBuffer.wrap(played.toByteArray()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
    }

    private static byte[] risingSamples() {
        ByteBuffer samples = ByteBuffer.allocate(SOUND_MILLIS * Short.BYTES).order(ByteOrder.LITTLE_ENDIAN);
        for (short i = 0; i < SOUND_MILLIS; i++) {
            samples.putShort(i);
        }

        return samples.array();
    }

    /**
     * Imitates a device that needs a while to start. Once its buffer is full, it only accepts as much as it has played.
     */
    private SourceDataLine slowLine() {
        return (SourceDataLine) Proxy.newProxyInstance(
                SoundtrackTest.class.getClassLoader(), new Class<?>[]{SourceDataLine.class},
                (_, method, arguments) -> switch (method.getName()) {
                    case "getFormat" -> FORMAT;
                    case "write" -> write((byte[]) arguments[0], (int) arguments[2]);
                    case "getLongFramePosition" -> Math.max(0, clockMillis() - STARTUP_DELAY_MILLIS);
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private int write(byte[] block, int length) {
        played.write(block, 0, length);
        int writtenMillis = played.size() / Short.BYTES;
        if (writtenMillis > BUFFER_MILLIS) {
            clock.set(TimeUnit.MILLISECONDS.toNanos(STARTUP_DELAY_MILLIS + writtenMillis - BUFFER_MILLIS));
        }

        if (clockMillis() >= fadeOutMillis) {
            soundtrack.fadeOut();
        }

        return length;
    }

    private long clockMillis() {
        return TimeUnit.NANOSECONDS.toMillis(clock.get());
    }
}
