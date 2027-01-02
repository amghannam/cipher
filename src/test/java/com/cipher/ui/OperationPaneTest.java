package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import java.nio.file.Path;
import java.util.Optional;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FxToolkitExtension.class)
class OperationPaneTest {

    @TempDir
    private Path directory;

    @Test
    void openingDeletedFolderExplainsWhatHappened() throws Exception {
        var deleted = directory.resolve("Restored files");
        var pane = FxToolkit.call(OperationPane::new);
        FxToolkit.run(() -> {
            new Scene(pane);
            pane.showSuccess("Files restored", "1 item", new ResultLocation(deleted, Optional.empty()));
            ((Button) pane.lookup("#openButton")).fire();
        });

        var status = (Label) find(pane, "#status");
        FxToolkit.await(() -> status.textProperty().map("This folder no longer exists."::equals));

        String details = ((Label) find(pane, "#details")).getText();
        assertTrue(details.contains("deleted") && details.contains(deleted.toString()), details);
        assertFalse(find(pane, "#openButton").isVisible());
    }

    private static Node find(OperationPane pane, String selector) throws Exception {
        return FxToolkit.call(() -> pane.lookup(selector));
    }
}
