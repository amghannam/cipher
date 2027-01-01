package com.cipher.ui;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;

/**
 * Plays interface sounds without delaying the interface. Systems without audio output stay silent.
 */
public final class SoundPlayer {

    private static final Logger LOGGER = LoggerFactory.getLogger(SoundPlayer.class);

    private final SettingsModel settings;

    /**
     * Creates a player.
     *
     * @param settings the source of the sound preferences
     */
    public SoundPlayer(SettingsModel settings) {
        this.settings = settings;
    }

    /**
     * Plays a sound if the user has enabled it.
     *
     * @param cue the event to accompany
     */
    public void play(SoundCue cue) {
        if (cue.isEnabled(settings.current().sounds())) {
            Thread.ofVirtual().name("cipher-sound").start(() -> playNow(cue));
        }
    }

    private static void playNow(SoundCue cue) {
        try (AudioInputStream audio = AudioSystem.getAudioInputStream(SoundPlayer.class.getResource(cue.resource()))) {
            Clip clip = AudioSystem.getClip();
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    clip.close();
                }
            });
            clip.open(audio);
            clip.start();
        } catch (IOException | LineUnavailableException | UnsupportedAudioFileException | IllegalArgumentException e) {
            LOGGER.debug("A sound could not be played ({})", e.getClass().getSimpleName());
        }
    }
}
