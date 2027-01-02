package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.event.ActionEvent;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FxToolkitExtension.class)
class FileBrowserPaneTest {

    @TempDir
    private Path directory;
    private Path folder;
    private Path container;
    private Path document;
    private FileBrowserPane browser;

    @BeforeEach
    void createFiles() throws Exception {
        directory = directory.toAbsolutePath().normalize();
        folder = Files.createDirectory(directory.resolve("z folder"));
        container = Files.writeString(directory.resolve("archive.CPH"), "12345");
        document = Files.writeString(directory.resolve("Document.txt"), "123");
    }

    @Test
    void foldersComeFirst() throws Exception {
        open(BrowserMode.FILES);

        assertEquals(List.of(folder, container, document), listedPaths());
    }

    @Test
    void containerModeOffersOtherTypesOnRequest() throws Exception {
        open(BrowserMode.CONTAINER);
        assertEquals(List.of(folder, container), listedPaths());

        FxToolkit.run(() -> ((CheckBox) browser.lookup("#showAllTypes")).setSelected(true));

        assertEquals(List.of(folder, container, document), listedPaths());
    }

    @Test
    void folderModeSelectsShownFolderUnlessAnotherIsSelected() throws Exception {
        open(BrowserMode.FOLDER);
        assertEquals(List.of(folder), listedPaths());
        assertEquals(List.of(directory), selection());

        select(0);

        assertEquals(List.of(folder), selection());
    }

    @Test
    void foldersCannotBeConfirmedAsFiles() throws Exception {
        open(BrowserMode.FILES);

        select(0, 1);
        assertFalse(isReady());

        FxToolkit.run(() -> table().getSelectionModel().clearSelection());
        select(1, 2);
        assertTrue(isReady());
        assertEquals(List.of(container, document), selection());
    }

    @Test
    void enterKeyOpensFolderAndBackspaceReturns() throws Exception {
        open(BrowserMode.FILES);
        select(0);

        press(KeyCode.ENTER);
        awaitFolder(folder);
        press(KeyCode.BACK_SPACE);
        awaitFolder(directory);

        assertEquals(folder, FxToolkit.call(() -> table().getSelectionModel().getSelectedItem().path()));
    }

    @Test
    void enterKeyConfirmsFile() throws Exception {
        var confirmed = new AtomicBoolean();
        open(BrowserMode.FILES);
        FxToolkit.run(() -> browser.setOnConfirmed(() -> confirmed.set(true)));
        select(1);

        press(KeyCode.ENTER);

        assertTrue(confirmed.get());
    }

    @Test
    void filterHidesAndDeselectsOtherEntries() throws Exception {
        open(BrowserMode.FILES);
        select(1);

        FxToolkit.run(() -> ((TextField) browser.lookup("#filterField")).setText("DOC"));

        assertEquals(List.of(document), listedPaths());
        assertEquals(List.of(), selection());
    }

    @Test
    void enteredFilePathSelectsFile() throws Exception {
        open(BrowserMode.FILES);
        FxToolkit.run(() -> browser.open(folder));
        awaitFolder(folder);

        enterPath("\"" + document + "\"");
        awaitFolder(directory);

        assertEquals(List.of(document), selection());
    }

    @Test
    void unusablePathsAreExplained() throws Exception {
        open(BrowserMode.FILES);

        enterPath("relative");
        assertEquals("Enter the full path of a folder", shownStatus());

        enterPath(directory.resolve("missing").toString());
        FxToolkit.await(() -> status().textProperty().map("A file or folder could not be found."::equals));
        assertEquals(directory, FxToolkit.call(() -> browser.folder().orElseThrow()));
    }

    @Test
    void folderCannotBeConfirmedWhileAnotherPathIsEntered() throws Exception {
        open(BrowserMode.FOLDER);
        select(0);

        FxToolkit.run(() -> ((TextField) browser.lookup("#pathField")).setText(folder.toString()));
        assertFalse(isReady());
        assertEquals("Press Enter to open the entered path", shownStatus());

        enterPath(folder.toString());
        awaitFolder(folder);
        assertTrue(isReady());
        assertEquals(List.of(folder), selection());
    }

    @Test
    void newFolderIsCreatedAndOpened() throws Exception {
        open(BrowserMode.FOLDER);

        createFolder("bad/name");
        assertEquals("Enter a valid folder name", shownStatus());
        createFolder("n".repeat(300));
        assertEquals("Enter a valid folder name", shownStatus());
        createFolder("z folder");
        FxToolkit.await(() -> status().textProperty().map("This name is already in use"::equals));
        createFolder("Created");
        awaitFolder(directory.resolve("Created"));

        assertTrue(Files.isDirectory(directory.resolve("Created")));
        assertEquals(List.of(directory.resolve("Created")), selection());
    }

    private void open(BrowserMode mode) throws Exception {
        browser = FxToolkit.call(() -> new FileBrowserPane(mode));
        FxToolkit.run(() -> FxToolkit.layOut(browser).open(directory));
        awaitFolder(directory);
    }

    private void awaitFolder(Path expected) throws Exception {
        var path = (TextField) FxToolkit.call(() -> browser.lookup("#pathField"));
        FxToolkit.await(() -> path.textProperty().map(expected.toString()::equals));
        FxToolkit.await(() -> status().textProperty().map(text -> !text.equals("Opening folder")));
    }

    private void select(int... rows) throws Exception {
        FxToolkit.run(() -> {
            for (int row : rows) {
                table().getSelectionModel().select(row);
            }
        });
    }

    private void press(KeyCode key) throws Exception {
        FxToolkit.run(() -> table().fireEvent(
                new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, false, false)));
    }

    private void enterPath(String path) throws Exception {
        FxToolkit.run(() -> submit("#pathField", path));
    }

    private void createFolder(String name) throws Exception {
        FxToolkit.run(() -> submit("#newFolderName", name));
    }

    private void submit(String selector, String text) {
        var field = (TextField) browser.lookup(selector);
        field.setText(text);
        field.fireEvent(new ActionEvent());
    }

    private List<Path> listedPaths() throws Exception {
        return FxToolkit.call(() -> table().getItems().stream().map(FolderEntry::path).toList());
    }

    private List<Path> selection() throws Exception {
        return FxToolkit.call(browser::selection);
    }

    private boolean isReady() throws Exception {
        return FxToolkit.call(() -> browser.readyProperty().get());
    }

    private String shownStatus() throws Exception {
        return FxToolkit.call(() -> status().getText());
    }

    @SuppressWarnings("unchecked")
    private EntryTable<FolderEntry> table() {
        return (EntryTable<FolderEntry>) browser.lookup("#table");
    }

    private Label status() {
        return (Label) browser.lookup("#status");
    }
}
