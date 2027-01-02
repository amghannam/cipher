package com.cipher.ui;

import com.cipher.FxToolkit;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javafx.animation.PauseTransition;
import javafx.scene.input.Clipboard;
import javafx.scene.input.DataFormat;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PassphraseClipboardTest {

    private static final String PASSPHRASE = "copper lantern orbit";

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        FxToolkit.start();
    }

    @Test
    void copyIsExcludedFromHistory() throws Exception {
        FxToolkit.run(() -> {
            new PassphraseClipboard().copy(PASSPHRASE);

            assertEquals(PASSPHRASE, Clipboard.getSystemClipboard().getString());
            assertTrue(Clipboard.getSystemClipboard().hasContent(
                    DataFormat.lookupMimeType("ExcludeClipboardContentFromMonitorProcessing")));
        });
    }

    @Test
    void clearingRemovesPassphrase() throws Exception {
        FxToolkit.run(() -> {
            var clipboard = new PassphraseClipboard();
            clipboard.copy(PASSPHRASE);

            clipboard.clear();

            assertFalse(Clipboard.getSystemClipboard().hasString());
        });
    }

    @Test
    void clearingKeepsOtherContent() throws Exception {
        FxToolkit.run(() -> {
            var clipboard = new PassphraseClipboard();
            clipboard.copy(PASSPHRASE);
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
}
