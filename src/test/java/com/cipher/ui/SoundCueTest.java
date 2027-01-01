package com.cipher.ui;

import com.cipher.config.Settings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundCueTest {

    private static final double MAXIMUM_SECONDS = 1.3;

    @ParameterizedTest
    @EnumSource
    void everySoundIsReadableAndShort(SoundCue cue) throws Exception {
        try (AudioInputStream audio = AudioSystem.getAudioInputStream(SoundCue.class.getResource(cue.resource()))) {
            double seconds = audio.getFrameLength() / audio.getFormat().getFrameRate();

            assertTrue(seconds > 0 && seconds <= MAXIMUM_SECONDS, seconds + " seconds");
        }
    }

    @Test
    void signInSoundFollowsCompletionPreference() {
        assertTrue(SoundCue.ACCESS_GRANTED.isEnabled(new Settings.Sounds(true, true, false, false)));
        assertFalse(SoundCue.ACCESS_GRANTED.isEnabled(new Settings.Sounds(true, false, true, true)));
        assertFalse(SoundCue.ACCESS_GRANTED.isEnabled(new Settings.Sounds(false, true, true, true)));
    }
}
