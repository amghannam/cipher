package com.cipher.ui;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Plays the interface sounds that the user has enabled. {@link SoundOutput} sends them to the audio device.
 */
public final class SoundPlayer {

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
        this(settings, device, SoundOutput::play);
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
        var enabled = Stream.of(cues).filter(this::isEnabled).toList();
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
            SoundOutput.accompany(cue, soundtrack);
        }

        return soundtrack;
    }

    private boolean isEnabled(SoundCue cue) {
        return cue.isEnabled(settings.current().sounds());
    }
}
