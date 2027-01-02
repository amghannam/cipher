package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.ui.control.Fact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FxToolkitExtension.class)
class AboutPaneTest {

    @Test
    void runtimeAndInterfaceLibraryAreDistinguished() throws Exception {
        FxToolkit.run(() -> {
            var pane = new AboutPane();

            assertTrue(text(pane, "#javaRuntime").startsWith(System.getProperty("java.version") + " ("));
            assertEquals("JavaFX " + System.getProperty("javafx.version"), text(pane, "#interfaceLibrary"));
        });
    }

    private static String text(AboutPane pane, String selector) {
        return ((Fact) pane.lookup(selector)).getValue();
    }
}
