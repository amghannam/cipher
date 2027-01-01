package com.cipher.ui;

import com.cipher.config.Settings;
import com.cipher.operation.OperationStatus;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundCueTest {

    private static final double MAXIMUM_SECONDS = 1.3;
    private static final double MAXIMUM_STARTUP_SECONDS = 6; // The animation and the time in which the sound fades.

    @ParameterizedTest
    @EnumSource
    void everySoundIsReadableAndShort(SoundCue cue) throws Exception {
        try (var audio = AudioSystem.getAudioInputStream(SoundCue.class.getResource(cue.resource()))) {
            double seconds = audio.getFrameLength() / audio.getFormat().getFrameRate();

            double maximum = cue == SoundCue.STARTUP ? MAXIMUM_STARTUP_SECONDS : MAXIMUM_SECONDS;
            assertTrue(seconds > 0 && seconds <= maximum, seconds + " seconds");
        }
    }

    @Test
    void startupSoundHasFormatThatCanBeFaded() throws Exception {
        try (var audio = AudioSystem.getAudioInputStream(SoundCue.class.getResource(SoundCue.STARTUP.resource()))) {
            assertEquals(AudioFormat.Encoding.PCM_SIGNED, audio.getFormat().getEncoding());
            assertEquals(Short.SIZE, audio.getFormat().getSampleSizeInBits());
            assertFalse(audio.getFormat().isBigEndian());
        }
    }

    @ParameterizedTest
    @EnumSource(names = {"STARTUP", "ACCESS_GRANTED", "SIGNED_OUT"})
    void sessionSoundsFollowCompletionPreference(SoundCue cue) {
        assertTrue(cue.isEnabled(new Settings.Sounds(true, true, false, false)));
        assertFalse(cue.isEnabled(new Settings.Sounds(true, false, true, true)));
        assertFalse(cue.isEnabled(new Settings.Sounds(false, true, true, true)));
    }

    @Test
    void everyOutcomeHasItsOwnSound() {
        assertEquals(SoundCue.COMPLETION, SoundCue.forOutcome(OperationStatus.COMPLETED));
        assertEquals(SoundCue.FAILURE, SoundCue.forOutcome(OperationStatus.FAILED));
        assertEquals(SoundCue.NOTIFICATION, SoundCue.forOutcome(OperationStatus.CANCELLED));
        assertThrows(IllegalArgumentException.class, () -> SoundCue.forOutcome(OperationStatus.IN_PROGRESS));
    }
}
