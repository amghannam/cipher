package com.cipher.ui;

import com.cipher.FxToolkit;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OperationPaneTest {

    @TempDir
    private Path directory;

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        FxToolkit.start();
    }

    @Test
    void openingDeletedFolderExplainsWhatHappened() throws Exception {
        Path deleted = directory.resolve("Restored files");
        OperationPane pane = FxToolkit.call(OperationPane::new);
        FxToolkit.run(() -> {
            new Scene(pane);
            pane.showSuccess("Files restored", "1 item", deleted);
            ((Button) pane.lookup("#openButton")).fire();
        });

        Label status = (Label) find(pane, "#status");
        FxToolkit.await(() -> status.textProperty().map("This folder no longer exists."::equals));

        String details = ((Label) find(pane, "#details")).getText();
        assertTrue(details.contains("deleted") && details.contains(deleted.toString()), details);
        assertFalse(find(pane, "#openButton").isVisible());
    }

    private static Node find(OperationPane pane, String selector) throws Exception {
        return FxToolkit.call(() -> pane.lookup(selector));
    }
}
