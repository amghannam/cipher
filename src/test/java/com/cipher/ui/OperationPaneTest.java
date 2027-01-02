package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.exception.LeftoverContents;
import com.cipher.operation.FailureDescription;
import com.cipher.operation.LeftoverOutput;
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
import static org.junit.jupiter.api.Assertions.assertSame;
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

    @Test
    void lateFailureToOpenFolderDoesNotHideRunningOperation() throws Exception {
        var missing = new ResultLocation(directory.resolve("Restored files"), Optional.empty());
        var pane = FxToolkit.call(OperationPane::new);

        FxToolkit.run(() -> {
            pane.showSuccess("Files restored", "1 item", missing);
            pane.begin();
            pane.showOpeningFailure(missing, FailureDescription.of(new IllegalStateException()));
        });

        assertTrue(find(pane, "#cancelButton").isVisible());
    }

    @Test
    void remainingTemporaryFilesAreNamed() throws Exception {
        var remaining = directory.resolve(".cipher-1.partial");
        var pane = FxToolkit.call(OperationPane::new);

        FxToolkit.run(() -> {
            pane.showCancelled();
            pane.showLeftover(new LeftoverOutput(remaining, LeftoverContents.DECRYPTED));
        });

        var warning = (Label) find(pane, "#leftoverWarning");
        assertTrue(warning.isVisible());
        assertTrue(warning.getText().contains("decrypted files") && warning.getText().contains(remaining.toString()));
        assertTrue(find(pane, "#openButton").isVisible());
    }

    @Test
    void warningDisappearsWithNextOperation() throws Exception {
        var pane = FxToolkit.call(OperationPane::new);

        FxToolkit.run(() -> {
            pane.showLeftover(new LeftoverOutput(directory, LeftoverContents.ENCRYPTED));
            pane.begin();
        });

        assertFalse(find(pane, "#leftoverWarning").isVisible());
        assertFalse(find(pane, "#openButton").isVisible());
    }

    @Test
    void cancelButtonIsNotFocusedAtStart() throws Exception {
        FxToolkit.run(() -> {
            var pane = new OperationPane();
            var scene = new Scene(pane);

            pane.begin();

            assertSame(pane, scene.getFocusOwner());
        });
    }

    private static Node find(OperationPane pane, String selector) throws Exception {
        return FxToolkit.call(() -> pane.lookup(selector));
    }
}
