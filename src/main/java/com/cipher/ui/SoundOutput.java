package com.cipher.ui;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sends sounds to the audio device on separate threads, so that the interface never waits for it. Systems without audio
 * output stay silent.
 */
final class SoundOutput {

    private static final Logger LOGGER = LoggerFactory.getLogger(SoundOutput.class);
    private static final Duration EXIT_LIMIT = Duration.ofSeconds(2); // In case the audio device does not respond.

    private SoundOutput() {
        // Prevents instantiation because every sound is played on its own.
    }

    /**
     * Plays sounds without blocking. Sounds that are passed together are joined into a single one.
     *
     * @param cues the sounds in order
     */
    static void play(List<SoundCue> cues) {
        var sound = Thread.ofVirtual().name("cipher-sound").start(() -> attempt(() -> playNow(cues)));
        if (cues.contains(SoundCue.EXIT)) {
            // The process ends without waiting for virtual threads, but not before this one.
            Thread.ofPlatform().name("cipher-exit-sound").daemon(false).start(() -> awaitEnd(sound));
        }
    }

    /**
     * Plays a sound in step with an animation, without blocking.
     *
     * @param cue        the sound
     * @param soundtrack the timing, which waits for the start of the animation
     */
    static void accompany(SoundCue cue, Soundtrack soundtrack) {
        Thread.ofVirtual().name("cipher-soundtrack").start(() -> attempt(() -> playNow(cue, soundtrack)));
    }

    /**
     * Joins sounds, so that each one starts with the sample after the last one of its predecessor.
     *
     * @param cues the sounds in order
     * @return the joined sound in the format of the audio device
     * @throws IOException                   if a sound cannot be read
     * @throws UnsupportedAudioFileException if a sound has an unknown format
     */
    static AudioInputStream join(List<SoundCue> cues) throws IOException, UnsupportedAudioFileException {
        var samples = new ByteArrayOutputStream();
        for (var cue : cues) {
            try (var audio = open(cue);
                 var converted = AudioSystem.getAudioInputStream(AudioDevice.FORMAT, audio)) {
                converted.transferTo(samples);
            }
        }

        return new AudioInputStream(new ByteArrayInputStream(samples.toByteArray()), AudioDevice.FORMAT,
                samples.size() / AudioDevice.FORMAT.getFrameSize());
    }

    private static void awaitEnd(Thread sound) {
        try {
            sound.join(EXIT_LIMIT);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
    }

    private static void playNow(SoundCue cue, Soundtrack soundtrack)
            throws IOException, LineUnavailableException, UnsupportedAudioFileException {
        try (var audio = open(cue);
             var line = AudioSystem.getSourceDataLine(audio.getFormat())) {
            line.open(audio.getFormat(), Soundtrack.bufferSize(audio.getFormat()));
            line.start();
            soundtrack.play(audio, line);
            line.drain();
        }
    }

    private static void playNow(List<SoundCue> cues)
            throws IOException, LineUnavailableException, UnsupportedAudioFileException, InterruptedException {
        var ended = new CountDownLatch(1);
        try (var audio = join(cues); var clip = AudioSystem.getClip()) {
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    ended.countDown();
                }
            });
            clip.open(audio);
            clip.start();
            ended.await();
        }
    }

    private static AudioInputStream open(SoundCue cue) throws IOException, UnsupportedAudioFileException {
        return AudioSystem.getAudioInputStream(SoundOutput.class.getResource(cue.resource()));
    }

    private static void attempt(Playback playback) {
        try {
            playback.run();
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        } catch (IOException | LineUnavailableException | UnsupportedAudioFileException | IllegalArgumentException e) {
            LOGGER.debug("A sound could not be played ({})", e.getClass().getSimpleName());
        }
    }

    /**
     * A sound that is played until its end.
     */
    @FunctionalInterface
    private interface Playback {

        void run() throws IOException, LineUnavailableException, UnsupportedAudioFileException, InterruptedException;
    }
}
