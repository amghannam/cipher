package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.ui.control.DirectoryField;
import java.nio.file.Path;
import java.util.Optional;
import javafx.beans.property.SimpleBooleanProperty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FxToolkitExtension.class)
class CheckedFolderTest {

    private final SimpleBooleanProperty checking = new SimpleBooleanProperty();

    @TempDir
    private Path directory;
    private DirectoryField field;
    private CheckedFolder folder;

    @BeforeEach
    void createField() throws Exception {
        FxToolkit.run(() -> {
            field = new DirectoryField();
            folder = new CheckedFolder(field, () -> checking.set(folder.isChecking()));
        });
    }

    @Test
    void folderIsUnknownUntilTheCheckEnds() throws Exception {
        FxToolkit.run(() -> {
            field.textProperty().set(directory.toString());

            assertTrue(folder.isChecking());
            assertEquals(Optional.empty(), folder.folder());
        });
        FxToolkit.await(() -> checking.not());

        assertEquals(Optional.of(directory), FxToolkit.call(() -> folder.folder()));
    }

    @Test
    void latestTextCounts() throws Exception {
        FxToolkit.run(() -> {
            field.textProperty().set(directory.toString());
            field.textProperty().set(directory.resolve("missing").toString());
        });
        FxToolkit.await(() -> checking.not());

        assertEquals(Optional.empty(), FxToolkit.call(() -> folder.folder()));
    }

    @Test
    void emptyTextNeedsNoCheck() throws Exception {
        FxToolkit.run(() -> {
            field.textProperty().set(directory.toString());
            field.textProperty().set(" ");

            assertTrue(folder.isBlank());
            assertFalse(folder.isChecking());
        });
    }
}
