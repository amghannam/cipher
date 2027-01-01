package com.cipher.ui;

import java.io.IOException;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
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

    private final SettingsModel settings;
    private final AudioDevice device;

    /**
     * Creates a player.
     *
     * @param settings the source of the sound preferences
     * @param device   the audio output, which all players share
     */
    public SoundPlayer(SettingsModel settings, AudioDevice device) {
        this.settings = settings;
        this.device = device;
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
     * Plays a sound if the user has enabled it.
     *
     * @param cue the event to accompany
     */
    public void play(SoundCue cue) {
        prepareDevice(); // The user may have turned sounds on since the start of the session.
        if (cue.isEnabled(settings.current().sounds())) {
            Thread.ofVirtual().name("cipher-sound").start(() -> playNow(cue));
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
        if (cue.isEnabled(settings.current().sounds())) {
            Thread.ofVirtual().name("cipher-soundtrack").start(() -> playNow(cue, soundtrack));
        }

        return soundtrack;
    }

    private static void playNow(SoundCue cue, Soundtrack soundtrack) {
        try (var audio = AudioSystem.getAudioInputStream(SoundPlayer.class.getResource(cue.resource()));
             var line = AudioSystem.getSourceDataLine(audio.getFormat())) {
            line.open(audio.getFormat(), Soundtrack.bufferSize(audio.getFormat()));
            line.start();
            soundtrack.play(audio, line);
            line.drain();
        } catch (IOException | LineUnavailableException | UnsupportedAudioFileException | IllegalArgumentException e) {
            logFailure(e);
        }
    }

    private static void playNow(SoundCue cue) {
        try (var audio = AudioSystem.getAudioInputStream(SoundPlayer.class.getResource(cue.resource()))) {
            Clip clip = AudioSystem.getClip();
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    clip.close();
                }
            });
            clip.open(audio);
            clip.start();
        } catch (IOException | LineUnavailableException | UnsupportedAudioFileException | IllegalArgumentException e) {
            logFailure(e);
        }
    }

    private static void logFailure(Exception failure) {
        LOGGER.debug("A sound could not be played ({})", failure.getClass().getSimpleName());
    }
}
