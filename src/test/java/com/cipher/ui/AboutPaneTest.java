package com.cipher.ui;

import com.cipher.FxToolkit;
import javafx.scene.control.Label;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AboutPaneTest {

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        FxToolkit.start();
    }

    @Test
    void runtimeAndInterfaceLibraryAreDistinguished() throws Exception {
        FxToolkit.run(() -> {
            var pane = new AboutPane();

            assertTrue(text(pane, "#javaRuntime").startsWith(System.getProperty("java.version") + " ("));
            assertEquals("JavaFX " + System.getProperty("javafx.version"), text(pane, "#interfaceLibrary"));
        });
    }

    private static String text(AboutPane pane, String selector) {
        return ((Label) pane.lookup(selector)).getText();
    }
}
