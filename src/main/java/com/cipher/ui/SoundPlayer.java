package com.cipher.ui;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Plays interface sounds without delaying the interface. Systems without audio output stay silent.
 */
public final class SoundPlayer {

    private static final Logger LOGGER = LoggerFactory.getLogger(SoundPlayer.class);
    private static final Duration EXIT_LIMIT = Duration.ofSeconds(2); // In case the audio device does not respond.

    private final SettingsModel settings;
    private final AudioDevice device;
    private final Consumer<List<SoundCue>> output;

    /**
     * Creates a player.
     *
     * @param settings the source of the sound preferences
     * @param device   the audio output, which all players share
     */
    public SoundPlayer(SettingsModel settings, AudioDevice device) {
        this(settings, device, SoundPlayer::start);
    }

    /**
     * Creates a player with a replaceable output.
     *
     * @param settings the source of the sound preferences
     * @param device   the audio output, which all players share
     * @param output   the action that plays enabled sounds in order without blocking
     */
    SoundPlayer(SettingsModel settings, AudioDevice device, Consumer<List<SoundCue>> output) {
        this.settings = settings;
        this.device = device;
        this.output = output;
    }

    /**
     * Makes sure that the next sound starts without a noticeable delay. Nothing happens if sounds are turned off.
     */
    public void prepareDevice() {
        if (settings.current().sounds().enabled()) {
            device.keepReady();
        }
    }

    /**
     * Plays the sounds that the user has enabled. Sounds that are passed together never overlap, because they are
     * joined into a single one. Separate calls play independently of each other.
     *
     * @param cues the events to accompany, in order
     */
    public void play(SoundCue... cues) {
        prepareDevice(); // The user may have turned sounds on since the start of the session.
        List<SoundCue> enabled = Stream.of(cues).filter(this::isEnabled).toList();
        if (!enabled.isEmpty()) {
            output.accept(enabled);
        }
    }

    /**
     * Prepares a sound that accompanies an animation. It stays silent if the user has disabled it.
     *
     * @param cue the animation to accompany
     * @return the sound, which waits for the start of the animation
     */
    Soundtrack prepare(SoundCue cue) {
        var soundtrack = new Soundtrack(System::nanoTime);
        if (isEnabled(cue)) {
            Thread.ofVirtual().name("cipher-soundtrack").start(() -> attempt(() -> playNow(cue, soundtrack)));
        }

        return soundtrack;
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
        for (SoundCue cue : cues) {
            try (var audio = open(cue);
                 var converted = AudioSystem.getAudioInputStream(AudioDevice.FORMAT, audio)) {
                converted.transferTo(samples);
            }
        }

        return new AudioInputStream(new ByteArrayInputStream(samples.toByteArray()), AudioDevice.FORMAT,
                samples.size() / AudioDevice.FORMAT.getFrameSize());
    }

    private boolean isEnabled(SoundCue cue) {
        return cue.isEnabled(settings.current().sounds());
    }

    private static void start(List<SoundCue> cues) {
        Thread sound = Thread.ofVirtual().name("cipher-sound").start(() -> attempt(() -> playNow(cues)));
        if (cues.contains(SoundCue.EXIT)) {
            // The process ends without waiting for virtual threads, but not before this one.
            Thread.ofPlatform().name("cipher-exit-sound").daemon(false).start(() -> awaitEnd(sound));
        }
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
        return AudioSystem.getAudioInputStream(SoundPlayer.class.getResource(cue.resource()));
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
