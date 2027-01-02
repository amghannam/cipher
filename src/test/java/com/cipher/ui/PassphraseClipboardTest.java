package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javafx.animation.PauseTransition;
import javafx.scene.input.Clipboard;
import javafx.scene.input.DataFormat;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FxToolkitExtension.class)
class PassphraseClipboardTest {

    private static final String PASSPHRASE = "copper lantern orbit";

    @Test
    void copyIsExcludedFromHistory() throws Exception {
        FxToolkit.run(() -> {
            copyPassphrase();

            assertEquals(PASSPHRASE, Clipboard.getSystemClipboard().getString());
            assertTrue(Clipboard.getSystemClipboard().hasContent(
                    DataFormat.lookupMimeType("ExcludeClipboardContentFromMonitorProcessing")));
        });
    }

    @Test
    void clearingRemovesPassphrase() throws Exception {
        FxToolkit.run(() -> {
            PassphraseClipboard clipboard = copyPassphrase();

            clipboard.clear();

            assertFalse(Clipboard.getSystemClipboard().hasString());
        });
    }

    @Test
    void clearingKeepsOtherContent() throws Exception {
        FxToolkit.run(() -> {
            PassphraseClipboard clipboard = copyPassphrase();
            Clipboard.getSystemClipboard().setContent(Map.of(DataFormat.PLAIN_TEXT, "shopping list"));

            clipboard.clear();

            assertEquals("shopping list", Clipboard.getSystemClipboard().getString());
        });
    }

    @Test
    void passphraseExpires() throws Exception {
        var lifetime = Duration.millis(50);
        var elapsed = new CountDownLatch(1);

        FxToolkit.run(() -> {
            new PassphraseClipboard(lifetime).copy(PASSPHRASE);
            var wait = new PauseTransition(lifetime.multiply(4));
            wait.setOnFinished(_ -> elapsed.countDown());
            wait.play();
        });

        assertTrue(elapsed.await(20, TimeUnit.SECONDS));
        assertFalse(FxToolkit.call(() -> Clipboard.getSystemClipboard().hasString()));
    }

    private static PassphraseClipboard copyPassphrase() {
        var clipboard = new PassphraseClipboard();
        clipboard.copy(PASSPHRASE);
        return clipboard;
    }
}
