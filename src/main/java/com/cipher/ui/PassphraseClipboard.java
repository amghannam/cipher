package com.cipher.ui;

import java.nio.ByteBuffer;
import javafx.animation.PauseTransition;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.util.Duration;

/**
 * Places generated passphrases on the system clipboard and removes them again.
 *
 * <p>A passphrase is removed after {@link #LIFETIME}, unless something else has replaced it on the clipboard by then.
 * Windows is asked to keep it out of the clipboard history and off other devices. Programs that read the clipboard
 * while the passphrase is there can still obtain it.
 */
public final class PassphraseClipboard {

    /**
     * How long a passphrase stays on the clipboard.
     */
    static final Duration LIFETIME = Duration.seconds(60);

    /**
     * The name that Windows defines for this request. The data that accompanies it has no meaning.
     */
    private static final DataFormat EXCLUSION_FROM_HISTORY =
            new DataFormat("ExcludeClipboardContentFromMonitorProcessing");

    private final PauseTransition expiry;
    private String copiedPassphrase;

    /**
     * Creates an interface to the system clipboard.
     */
    public PassphraseClipboard() {
        this(LIFETIME);
    }

    /**
     * Creates an interface to the system clipboard with a specific lifetime for passphrases.
     *
     * @param lifetime how long a passphrase stays on the clipboard
     */
    PassphraseClipboard(Duration lifetime) {
        expiry = new PauseTransition(lifetime);
        expiry.setOnFinished(_ -> clear());
    }

    /**
     * Removes the copied passphrase from the clipboard. Other contents of the clipboard are left alone.
     */
    public void clear() {
        expiry.stop();
        if (copiedPassphrase == null) {
            return;
        }

        var clipboard = Clipboard.getSystemClipboard();
        if (copiedPassphrase.equals(clipboard.getString())) {
            clipboard.clear();
        }

        copiedPassphrase = null;
    }

    /**
     * Copies a passphrase and schedules its removal.
     *
     * @param passphrase the passphrase
     */
    void copy(String passphrase) {
        var content = new ClipboardContent();
        content.putString(passphrase);
        content.put(EXCLUSION_FROM_HISTORY, ByteBuffer.wrap(new byte[1]));
        Clipboard.getSystemClipboard().setContent(content);

        copiedPassphrase = passphrase;
        expiry.playFromStart();
    }
}
