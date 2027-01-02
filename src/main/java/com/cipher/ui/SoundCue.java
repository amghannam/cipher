package com.cipher.ui;

import com.cipher.config.Settings;
import com.cipher.operation.OperationStatus;
import java.util.function.Predicate;

/**
 * The events that can be accompanied by a sound.
 */
public enum SoundCue {

    /**
     * The application started, and this sound accompanies its animation. The preference for successful operations
     * applies.
     */
    STARTUP("/sounds/startup.wav", Settings.Sounds::completion),

    /**
     * The user entered a digit of the access code. All digits sound the same, so that listening does not reveal the
     * code. The preference for successful operations applies.
     */
    DIGIT_ENTERED("/sounds/digit-entered.wav", Settings.Sounds::completion),

    /**
     * The user signed in. The preference for successful operations applies.
     */
    ACCESS_GRANTED("/sounds/access-granted.wav", Settings.Sounds::completion),

    /**
     * The user signed out. The preference for successful operations applies.
     */
    SIGNED_OUT("/sounds/signed-out.wav", Settings.Sounds::completion),

    /**
     * The user closed the application with the exit button. The preference for successful operations applies.
     */
    EXIT("/sounds/exit.wav", Settings.Sounds::completion),

    /**
     * An operation completed successfully.
     */
    COMPLETION("/sounds/completion.wav", Settings.Sounds::completion),

    /**
     * An operation failed.
     */
    FAILURE("/sounds/failure.wav", Settings.Sounds::failure),

    /**
     * Something else needs the attention of the user.
     */
    NOTIFICATION("/sounds/notification.wav", Settings.Sounds::notification);

    private final String resource;
    private final Predicate<Settings.Sounds> preference;

    SoundCue(String resource, Predicate<Settings.Sounds> preference) {
        this.resource = resource;
        this.preference = preference;
    }

    /**
     * Returns the cue for the end of an operation.
     *
     * @param outcome the final status of the operation
     * @return the cue
     * @throws IllegalArgumentException if the status is not final
     */
    public static SoundCue forOutcome(OperationStatus outcome) {
        return switch (outcome) {
            case COMPLETED -> COMPLETION;
            case FAILED -> FAILURE;
            case CANCELLED -> NOTIFICATION;
            case PENDING, IN_PROGRESS -> throw new IllegalArgumentException("The operation has not ended");
        };
    }

    /**
     * Returns the location of the sound on the class path.
     *
     * @return the resource name
     */
    String resource() {
        return resource;
    }

    /**
     * Returns whether the user wants to hear this cue.
     *
     * @param sounds the sound preferences
     * @return {@code true} if sounds are enabled in general and for this cue
     */
    boolean isEnabled(Settings.Sounds sounds) {
        return sounds.enabled() && preference.test(sounds);
    }
}
