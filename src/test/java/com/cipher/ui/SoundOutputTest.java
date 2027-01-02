package com.cipher.ui;

import java.util.Arrays;
import java.util.List;
import javax.sound.sampled.AudioSystem;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;


import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SoundOutputTest {

    @ParameterizedTest
    @EnumSource(names = {"ACCESS_GRANTED", "FAILURE"})
    void joinedSoundsDoNotOverlap(SoundCue result) throws Exception {
        byte[] digit = samples(SoundCue.DIGIT_ENTERED);

        byte[] joined = samples(SoundCue.DIGIT_ENTERED, result);

        assertArrayEquals(digit, Arrays.copyOf(joined, digit.length));
        assertArrayEquals(samples(result), Arrays.copyOfRange(joined, digit.length, joined.length));
    }

    @ParameterizedTest
    @EnumSource
    void conversionKeepsDuration(SoundCue cue) throws Exception {
        try (var original = AudioSystem.getAudioInputStream(SoundCue.class.getResource(cue.resource()));
             var converted = SoundOutput.join(List.of(cue))) {
            assertEquals(original.getFrameLength(), converted.getFrameLength());
        }
    }

    private static byte[] samples(SoundCue... cues) throws Exception {
        try (var audio = SoundOutput.join(List.of(cues))) {
            return audio.readAllBytes();
        }
    }
}
