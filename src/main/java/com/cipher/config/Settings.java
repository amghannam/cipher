package com.cipher.config;

/**
 * The user preferences that persist between sessions.
 *
 * @param encryptionDirectory the default destination for new containers, or an empty string to use the directory of the
 *                            first selected item
 * @param decryptionDirectory the default destination for decrypted files, or an empty string to use the directory of
 *                            the container
 * @param startupAnimation    whether an animation with sound introduces the application
 * @param verifyContainers    whether new containers are read back before they are used
 * @param sounds              the interface sound preferences
 * @param confirmations       the preferences for optional confirmation dialogs
 */
public record Settings(
        String encryptionDirectory, String decryptionDirectory, boolean startupAnimation, boolean verifyContainers,
        Sounds sounds, Confirmations confirmations) {

    /**
     * The interface sound preferences.
     *
     * @param enabled      whether any sound is played
     * @param completion   whether sounds mark successful operations, the startup, entered digits, signing in,
     *                     signing out, and exiting
     * @param failure      whether a sound marks failed operations and denied access
     * @param notification whether a sound marks cancelled operations
     */
    public record Sounds(boolean enabled, boolean completion, boolean failure, boolean notification) {
    }

    /**
     * The preferences for confirmations that do not protect data. Confirmations that do are always shown.
     *
     * @param clearQueue    whether to confirm before the encryption queue is cleared
     * @param clearActivity whether to confirm before the activity history is cleared
     */
    public record Confirmations(boolean clearQueue, boolean clearActivity) {
    }

    /**
     * Returns the settings of a new installation.
     *
     * @return the default settings
     */
    public static Settings defaults() {
        return new Settings(
                "", "", true, true, new Sounds(true, true, true, true), new Confirmations(true, true));
    }
}
