package com.cipher.application;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.SilentSettings;
import com.cipher.config.SettingsStore;
import com.cipher.container.EntryPath;
import com.cipher.container.EntryType;
import com.cipher.container.Manifest;
import com.cipher.container.ManifestEntry;
import com.cipher.operation.OperationTask;
import com.cipher.operation.OperationType;
import com.cipher.service.VerificationResult;
import com.cipher.ui.AudioDevice;
import com.cipher.ui.ContainerSelectionController;
import com.cipher.ui.EncryptionQueueController;
import com.cipher.ui.LoginController;
import com.cipher.ui.ShellController;
import com.cipher.ui.control.DirectoryField;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.event.ActionEvent;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises the real views, controllers, and services together.
 */
@ExtendWith(FxToolkitExtension.class)
class UserInterfaceIntegrationTest {

    private static final double TABLE_HEIGHT = 600;
    private static final String PASSPHRASE = "copper lantern orbit";
    private static final String SAMPLE_PASSPHRASE = "compatibility sample";

    @TempDir
    private Path directory;
    private CompositionRoot components;

    @BeforeEach
    void createComponents() throws Exception {
        Files.createDirectories(directory.resolve("config"));
        SilentSettings.saveTo(directory.resolve("config"));
        components = FxToolkit.call(() -> new CompositionRoot(
                new Stage(), directory.resolve("config"), new AudioDevice()));
    }

    @AfterEach
    void stopRunner() {
        components.runner().close();
    }

    @Test
    void encryptionIsUnavailableUntilInputIsComplete() throws Exception {
        FXMLLoader view = load("/fxml/encrypt.fxml");

        FxToolkit.run(() -> {
            assertTrue(button(view).isDisabled());
            assertEquals("Add files or folders to continue.", hint(view));
        });
    }

    @Test
    void encryptedFileCanBeDecryptedThroughInterface() throws Exception {
        Path container = encryptThroughInterface();

        decryptThroughInterface(container);

        assertEquals("private", Files.readString(directory.resolve("notes (2)/notes.txt")));
    }

    @Test
    void resettingEncryptionKeepsQueueAndRestoresSuggestions() throws Exception {
        Path source = writeNotes();
        FXMLLoader view = load("/fxml/encrypt.fxml");

        FxToolkit.run(() -> {
            queueOf(view).add(List.of(source));
        });
        awaitDestination(view);
        FxToolkit.run(() -> {
            var queue = queueOf(view);
            var name = (TextField) view.getNamespace().get("nameField");
            var destination = (DirectoryField) view.getNamespace().get("directoryField");
            enterPassphrase(view);
            name.setText("Other");
            destination.textProperty().set("Elsewhere");

            fire(view, "#resetButton");

            assertPassphraseCleared(view);
            assertEquals("notes", name.getText());
            assertEquals(directory.toString(), destination.textProperty().get());
            assertEquals(List.of(source), queue.paths());
        });
    }

    @Test
    void generatedPassphraseMustBeSavedBeforeEncryption() throws Exception {
        FXMLLoader view = loadWithQueuedFile();
        FxToolkit.run(() -> {
            fire(view, "#generateButton");
            assertEquals("Save the generated passphrase, then confirm that you did.", hint(view));
            fire(view, "#saved");
        });

        performOperation(view);

        FxToolkit.run(() -> {
            assertEquals("", generatedPassphrase(view).getText());
            assertFalse(generatedPassphrase(view).getParent().isVisible());
            assertPassphraseCleared(view);
        });
        assertTrue(Files.isRegularFile(directory.resolve("notes.cph")));
    }

    @Test
    void copiedPassphraseMatchesDisplayedAndEnteredOne() throws Exception {
        FXMLLoader view = load("/fxml/encrypt.fxml");

        FxToolkit.run(() -> {
            fire(view, "#generateButton");
            fire(view, "#copyButton");

            String displayed = generatedPassphrase(view).getText();
            assertEquals(displayed, passphraseInputs(view).getFirst().getText());
            assertEquals(displayed, Clipboard.getSystemClipboard().getString());
            assertEquals("Copied to the clipboard for 60 seconds. You can copy it again until encryption starts.",
                    ((Label) generatedPassphrase(view).getParent().lookup("#notice")).getText());
        });
    }

    @Test
    void generatingAgainRequiresNewConfirmation() throws Exception {
        FXMLLoader view = load("/fxml/encrypt.fxml");

        FxToolkit.run(() -> {
            fire(view, "#generateButton");
            fire(view, "#copyButton");
            var saved = (CheckBox) find(view, "#saved");
            saved.fire();

            fire(view, "#generateButton");

            assertFalse(saved.isSelected());
            assertFalse(Clipboard.getSystemClipboard().hasString());
        });
    }

    @Test
    void editingGeneratedPassphraseRequiresRepetition() throws Exception {
        FXMLLoader view = loadWithQueuedFile();

        FxToolkit.run(() -> {
            fire(view, "#generateButton");
            fire(view, "#saved");

            passphraseInputs(view).getFirst().appendText("s");

            assertFalse(generatedPassphrase(view).getParent().isVisible());
            assertTrue(passphraseInputs(view).getLast().getParent().getParent().isVisible());
        });
        FxToolkit.await(() -> hintLabel(view).textProperty()
                .map("Repeat the same passphrase to confirm it."::equals));
    }

    @Test
    void patternsAreNotAcceptedAsPassphrase() throws Exception {
        FXMLLoader view = loadWithQueuedFile();

        FxToolkit.run(() -> {
            passphraseInputs(view).forEach(input -> input.setText("aaaaaaaaaaaa"));

            assertEquals("This passphrase is too easy to guess. Avoid repetitions, sequences, and common words.",
                    hint(view));
            assertTrue(button(view).isDisabled());
        });
    }

    @Test
    void folderThatDisappearsIsNoticedAtTheStart() throws Exception {
        Path destination = Files.createDirectory(directory.resolve("gone"));
        FXMLLoader view = loadWithQueuedFile();

        FxToolkit.run(() -> {
            ((DirectoryField) view.getNamespace().get("directoryField")).textProperty().set(destination.toString());
            enterPassphrase(view);
            assertEquals("Checking the destination folder.", hint(view));
        });
        Button start = FxToolkit.call(() -> button(view));
        FxToolkit.await(() -> start.disabledProperty().map(disabled -> !disabled));
        Files.delete(destination);

        FxToolkit.run(start::fire);

        Label hint = FxToolkit.call(() -> hintLabel(view));
        FxToolkit.await(() -> hint.textProperty().map("Select an existing destination folder."::equals));
        assertFalse(FxToolkit.call(() -> components.context().operations().isBusy()));
    }

    @Test
    void driveIsExplainedAsUnreadableContainer() throws Exception {
        FXMLLoader view = load("/fxml/decrypt.fxml");
        var selection = (ContainerSelectionController) view.getNamespace().get("selectionController");

        FxToolkit.run(() -> selection.select(directory.toAbsolutePath().getRoot()));

        var structure = (Label) FxToolkit.call(() -> find(view, "#structure"));
        FxToolkit.await(() -> structure.textProperty().map("File not readable"::equals));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/fxml/decrypt.fxml", "/fxml/inspect.fxml"})
    void resettingDeselectsContainer(String resource) throws Exception {
        FXMLLoader view = loadWithSelectedContainer(resource);
        var selection = (ContainerSelectionController) view.getNamespace().get("selectionController");

        FxToolkit.run(() -> {
            enterPassphrase(view);
            fire(view, "#resetButton");

            assertTrue(selection.validContainer().isEmpty());
            assertPassphraseCleared(view);
            assertEquals("Select a valid container to continue.", hint(view));
            if (view.getNamespace().get("directoryField") instanceof DirectoryField destination) {
                assertEquals("", destination.textProperty().get());
            }
        });
    }

    @Test
    void queueKeepsOrderBySize() throws Exception {
        FXMLLoader view = load("/fxml/encrypt.fxml");
        var queue = queueOf(view);
        TableView<?> table = FxToolkit.call(() -> (TableView<?>) find(view, ".table-view"));
        FxToolkit.run(() -> {
            sortByColumn(table, 2);
            queue.add(List.of(writeSized("large", 10_000_000), writeSized("medium", 2_000), writeSized("small", 300)));
        });
        awaitHint(view, "Enter a passphrase");
        assertEquals(List.of("300 bytes", "2.0 KB", "9.5 MB"), FxToolkit.call(() -> texts(table, 2)));

        FxToolkit.run(() -> queue.add(List.of(writeSized("other", 1_000_000))));
        awaitHint(view, "Enter a passphrase");

        assertEquals(List.of("300 bytes", "2.0 KB", "976.6 KB", "9.5 MB"), FxToolkit.call(() -> texts(table, 2)));
    }

    @Test
    void activityIsSortedByAmountOfData() throws Exception {
        FXMLLoader view = load("/fxml/activity.fxml");
        TableView<?> table = FxToolkit.call(() -> (TableView<?>) find(view, ".table-view"));
        FxToolkit.run(() -> sortByColumn(table, 3));

        for (int bytes : List.of(10_000_000, 300, 2_000)) {
            runOperation(bytes);
        }

        assertEquals(List.of("300 bytes", "2.0 KB", "9.5 MB"), FxToolkit.call(() -> texts(table, 3)));
    }

    @Test
    void removingRequiresSelection() throws Exception {
        FXMLLoader view = loadWithQueuedFile();

        FxToolkit.run(() -> {
            var selection = ((TableView<?>) find(view, ".table-view")).getSelectionModel();
            selection.select(0);
            assertFalse(find(view, "#removeButton").isDisabled());

            selection.clearSelection();
            assertTrue(find(view, "#removeButton").isDisabled());
        });
    }

    @Test
    void focusStaysOnStartButtonWhileFolderIsChecked() throws Exception {
        FXMLLoader view = loadWithSelectedContainer("/fxml/decrypt.fxml");
        FxToolkit.run(() -> enterPassphrase(view));
        Button start = FxToolkit.call(() -> button(view));
        FxToolkit.await(() -> start.disabledProperty().map(disabled -> !disabled));

        FxToolkit.run(() -> {
            start.requestFocus();
            var destination = (DirectoryField) view.getNamespace().get("directoryField");
            destination.textProperty().set(directory.resolve(".").toString());
            assertTrue(start.isDisabled());
        });
        assertFalse(FxToolkit.call(() -> find(view, "#resetButton").equals(start.getScene().getFocusOwner())));

        FxToolkit.await(() -> start.disabledProperty().map(disabled -> !disabled));
        assertEquals(start, FxToolkit.call(() -> start.getScene().getFocusOwner()));
    }

    @Test
    void earlierFailureDisappearsWhenContentsAreReadAgain() throws Exception {
        FXMLLoader view = loadWithSelectedContainer("/fxml/decrypt.fxml");
        Node pane = FxToolkit.call(() -> find(view, ".operation-pane"));
        FxToolkit.run(() -> {
            enterPassphrase(view);
            fire(view, "#selectButton");
        });
        FxToolkit.await(pane::visibleProperty);

        FxToolkit.run(() -> {
            fire(view, "#selectButton");

            assertFalse(pane.isVisible());
        });
    }

    @Test
    void onlySelectedItemsAreRestored() throws Exception {
        FXMLLoader view = loadWithSelectedContainer("/fxml/decrypt.fxml");
        FxToolkit.run(() -> {
            passphraseInputs(view).getFirst().setText(SAMPLE_PASSPHRASE);
            fire(view, "#selectButton");
        });
        Scene dialog = awaitDialog();
        FxToolkit.run(() -> selectFirstItem(dialog));
        assertEquals("1 selected item", FxToolkit.call(() -> ((Label) find(view, "#summary")).getText()));

        performOperation(view);

        assertTrue(Files.isDirectory(directory.resolve("sample/Documents")));
        assertEquals("Everything in the container",
                FxToolkit.call(() -> ((Label) find(view, "#summary")).getText()));
    }

    @Test
    void selectedItemsAreNotAppliedToAnotherContainer() throws Exception {
        FXMLLoader view = loadWithSelectedContainer("/fxml/decrypt.fxml");
        var selection = (ContainerSelectionController) view.getNamespace().get("selectionController");
        Path other = Files.copy(directory.resolve("sample.cph"), directory.resolve("other.cph"));
        FxToolkit.run(() -> {
            passphraseInputs(view).getFirst().setText(SAMPLE_PASSPHRASE);
            fire(view, "#selectButton");
        });
        Scene dialog = awaitDialog();

        FxToolkit.run(() -> selection.select(other));
        FxToolkit.await(() -> selection.inspectionProperty().map(inspection -> inspection.file().equals(other)));
        FxToolkit.run(() -> selectFirstItem(dialog));

        assertEquals("Everything in the container",
                FxToolkit.call(() -> ((Label) find(view, "#summary")).getText()));
    }

    @Test
    void folderWithNameOfContainerIsNotOfferedForReplacement() throws Exception {
        Files.createDirectory(directory.resolve("notes.cph"));
        FXMLLoader view = loadWithQueuedFile();
        FxToolkit.run(() -> enterPassphrase(view));

        performOperation(view);

        assertEquals("The output already exists.",
                FxToolkit.call(() -> ((Label) find(view, ".operation-pane").lookup("#status")).getText()));
    }

    @Test
    void resettingInspectionRestoresInitialState() throws Exception {
        FXMLLoader initial = load("/fxml/inspect.fxml");
        FXMLLoader view = loadWithSelectedContainer("/fxml/inspect.fxml");
        FxToolkit.run(() -> passphraseInputs(view).getFirst().setText(SAMPLE_PASSPHRASE));
        performOperation(view);

        FxToolkit.run(() -> {
            fire(view, "#resetButton");

            assertFalse(find(initial, "#contentsButton").isVisible());
            assertFalse(find(view, "#contentsButton").isVisible());
            assertEquals("Not verified", ((Label) find(initial, "#integrity")).getText());
            for (String label : List.of("#integrity", "#integrityExplanation")) {
                assertEquals(((Label) find(initial, label)).getText(), ((Label) find(view, label)).getText());
                assertEquals(find(initial, label).getPseudoClassStates(), find(view, label).getPseudoClassStates());
                assertEquals(find(initial, label).getStyleClass(), find(view, label).getStyleClass());
            }
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {SAMPLE_PASSPHRASE, PASSPHRASE})
    void resultIsNotShownForAnotherFile(String passphrase) throws Exception {
        FXMLLoader view = loadWithSelectedContainer("/fxml/inspect.fxml");
        var selection = (ContainerSelectionController) view.getNamespace().get("selectionController");
        Path other = writeNotes();
        FxToolkit.run(() -> {
            passphraseInputs(view).getFirst().setText(passphrase);
            button(view).addEventHandler(ActionEvent.ACTION, _ -> selection.select(other));
        });

        performOperation(view);

        FxToolkit.await(() -> selection.inspectionProperty().map(inspection -> inspection.file().equals(other)));
        FxToolkit.run(() -> {
            assertEquals("Not verified", ((Label) find(view, "#integrity")).getText());
            assertFalse(find(view, "#contentsButton").isVisible());
        });
    }

    @Test
    void contentsAreOfferedOnlyAfterVerification() throws Exception {
        FXMLLoader view = loadWithSelectedContainer("/fxml/inspect.fxml");
        assertFalse(FxToolkit.call(() -> find(view, "#contentsButton").isVisible()));
        FxToolkit.run(() -> passphraseInputs(view).getFirst().setText(SAMPLE_PASSPHRASE));

        performOperation(view);

        FxToolkit.run(() -> {
            assertTrue(find(view, "#contentsButton").isVisible());
            fire(view, "#resetButton");
            assertFalse(find(view, "#contentsButton").isVisible());
        });
    }

    @Test
    void wrongPassphraseIsExplainedAndCanBeCorrected() throws Exception {
        FXMLLoader view = loadWithSelectedContainer("/fxml/inspect.fxml");
        FxToolkit.run(() -> enterPassphrase(view));

        performOperation(view);

        FxToolkit.run(() -> {
            assertEquals("Verification failed", ((Label) find(view, "#integrity")).getText());
            assertFalse(passphraseInputs(view).getFirst().getText().isEmpty());
            assertFalse(button(view).isDisabled());
        });
    }

    @Test
    void turningOffStartupAnimationIsSaved() throws Exception {
        FXMLLoader view = load("/fxml/settings.fxml");

        FxToolkit.run(() -> {
            var startupAnimation = (CheckBox) find(view, "#startupAnimation");
            assertTrue(startupAnimation.isSelected());
            startupAnimation.fire();
        });

        assertFalse(new SettingsStore(directory.resolve("config")).load().startupAnimation());
    }

    @Test
    void settingsNameEverySavedChange() throws Exception {
        FXMLLoader view = load("/fxml/settings.fxml");
        var status = (Label) view.getNamespace().get("status");

        FxToolkit.run(() -> {
            fire(view, "#startupAnimation");
            assertEquals("Saved: startup animation turned off", status.getText());
            fire(view, "#soundsEnabled");
            assertEquals("Saved: interface sounds turned on", status.getText());
        });

        FxToolkit.await(() -> status.textProperty().map("Changes are saved automatically"::equals));
    }

    @Test
    void settingsNameFolderThatDoesNotExist() throws Exception {
        FXMLLoader view = load("/fxml/settings.fxml");

        FxToolkit.run(() -> {
            var folder = (DirectoryField) view.getNamespace().get("decryptionDirectory");
            folder.textProperty().set(directory.resolve("missing").toString());
        });

        var status = (Label) view.getNamespace().get("status");
        FxToolkit.await(() -> status.textProperty()
                .map("Not saved: enter an existing folder for decrypted files, or leave the field empty"::equals));
        assertEquals("", new SettingsStore(directory.resolve("config")).load().decryptionDirectory());
    }

    @Test
    void settingsSaveFolderOnceItIsFound() throws Exception {
        FXMLLoader view = load("/fxml/settings.fxml");
        var status = (Label) view.getNamespace().get("status");

        FxToolkit.run(() -> ((DirectoryField) view.getNamespace().get("encryptionDirectory"))
                .textProperty().set(directory.toString()));

        FxToolkit.await(() -> status.textProperty().map("Saved: folder for new containers changed"::equals));
        assertEquals(directory.toString(),
                new SettingsStore(directory.resolve("config")).load().encryptionDirectory());
    }

    @Test
    void exitButtonWorksDuringLockout() throws Exception {
        long end = System.currentTimeMillis() + 60_000;
        Files.writeString(directory.resolve("config/login.json"), "{\"lockedUntilMillis\": " + end + "}");
        FXMLLoader view = load("/fxml/login.fxml");
        var exited = new AtomicBoolean();

        FxToolkit.run(() -> {
            view.<LoginController>getController().setOnExit(() -> exited.set(true));
            var exit = (Button) find(view, ".quiet-button");
            assertFalse(exit.isDisabled());
            exit.fire();
        });

        assertTrue(exited.get());
    }

    private Path encryptThroughInterface() throws Exception {
        Files.createDirectory(directory.resolve("notes")); // Forces a numbered name for the restored folder.
        FXMLLoader view = loadWithQueuedFile();
        FxToolkit.run(() -> enterPassphrase(view));

        performOperation(view);

        FxToolkit.run(() -> assertPassphraseCleared(view));
        var container = directory.resolve("notes.cph");
        assertTrue(Files.isRegularFile(container));
        return container;
    }

    private static <R> void sortByColumn(TableView<R> table, int index) {
        table.getSortOrder().setAll(List.of(table.getColumns().get(index)));
    }

    /**
     * Returns the texts that the visible cells of a column show.
     */
    private static List<String> texts(TableView<?> table, int column) {
        table.setMinHeight(TABLE_HEIGHT);
        FxToolkit.layOut(table.getScene().getRoot());
        return table.lookupAll(".table-row-cell").stream()
                .<TableRow<?>>map(row -> (TableRow<?>) row)
                .filter(row -> !row.isEmpty())
                .sorted(Comparator.comparingInt(row -> row.getIndex()))
                .map(row -> ((TableCell<?, ?>) row.getChildrenUnmodifiable().get(column)).getText())
                .toList();
    }

    private Path writeSized(String name, int size) {
        try {
            return Files.write(directory.resolve(name), new byte[size]);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path writeNotes() throws IOException {
        return Files.writeString(directory.resolve("notes.txt"), "private");
    }

    private FXMLLoader loadWithQueuedFile() throws Exception {
        Path source = writeNotes();
        FXMLLoader view = load("/fxml/encrypt.fxml");
        var queue = queueOf(view);
        FxToolkit.run(() -> queue.add(List.of(source)));
        awaitHint(view, "Enter a passphrase");
        return view;
    }

    private static void awaitHint(FXMLLoader view, String beginning) throws Exception {
        Label hint = FxToolkit.call(() -> hintLabel(view));
        FxToolkit.await(() -> hint.textProperty().map(text -> text.startsWith(beginning)));
    }

    private FXMLLoader loadWithSelectedContainer(String resource) throws Exception {
        var container = directory.resolve("sample.cph");
        Files.copy(Path.of("src/test/resources/containers/sample-v1.cph"), container);
        FXMLLoader view = load(resource);
        var selection = (ContainerSelectionController) view.getNamespace().get("selectionController");
        FxToolkit.run(() -> selection.select(container));
        FxToolkit.await(() -> selection.inspectionProperty().isNotNull());
        return view;
    }

    private void decryptThroughInterface(Path container) throws Exception {
        FXMLLoader shell = load("/fxml/main.fxml");
        Parent decryptView = FxToolkit.call(() -> {
            shell.<ShellController>getController().openContainer(container);
            return (Parent) ((Pane) shell.getNamespace().get("content")).getChildren().getFirst();
        });
        FxToolkit.run(() -> ((TextField) decryptView.lookup(".password-field")).setText(PASSPHRASE));
        performOperation((Button) FxToolkit.call(() -> decryptView.lookup(".primary-button")));
    }

    private void performOperation(FXMLLoader view) throws Exception {
        performOperation(FxToolkit.call(() -> button(view)));
    }

    private void runOperation(int processedBytes) throws Exception {
        var outcome = new VerificationResult(
                new Manifest(List.of(new ManifestEntry(EntryType.FILE, EntryPath.parse("file"), processedBytes, 0))));
        var task = new OperationTask<>(OperationType.VERIFICATION, _ -> outcome);
        awaitOperation(() -> components.context().operations().start(task, new SilentObserver<>()));
    }

    private void performOperation(Button button) throws Exception {
        FxToolkit.await(() -> button.disabledProperty().map(disabled -> !disabled));
        awaitOperation(button::fire);
    }

    private void awaitOperation(Runnable start) throws Exception {
        var ended = new SimpleBooleanProperty();
        FxToolkit.run(() -> {
            components.context().operations().activeProperty()
                    .subscribe((previous, current) -> ended.set(previous != null && current == null));
            start.run();
        });
        FxToolkit.await(() -> ended);
        assertFalse(FxToolkit.call(() -> components.context().operations().isBusy()));
    }

    private void awaitDestination(FXMLLoader view) throws Exception {
        var destination = (DirectoryField) view.getNamespace().get("directoryField");
        FxToolkit.await(() -> destination.textProperty().map(directory.toString()::equals));
    }

    private static Scene awaitDialog() throws Exception {
        FxToolkit.await(() -> Bindings.isNotEmpty(Window.getWindows()));
        return FxToolkit.call(() -> Window.getWindows().getFirst().getScene());
    }

    private static void selectFirstItem(Scene dialog) {
        ((TableView<?>) dialog.getRoot().lookup(".table-view")).getSelectionModel().select(0);
        dialog.getRoot().lookupAll(".button").stream().map(Button.class::cast)
                .filter(button -> button.getText().equals("Select items")).forEach(Button::fire);
    }

    private FXMLLoader load(String resource) throws Exception {
        return FxToolkit.call(() -> {
            FXMLLoader view = components.viewLoader().load(resource);
            FxToolkit.layOut(view.<Parent>getRoot());
            return view;
        });
    }

    private static Button button(FXMLLoader view) {
        return (Button) find(view, ".primary-button");
    }

    private static void fire(FXMLLoader view, String button) {
        ((ButtonBase) find(view, button)).fire();
    }

    private static Node find(FXMLLoader view, String selector) {
        return view.<Parent>getRoot().lookup(selector);
    }

    private static EncryptionQueueController queueOf(FXMLLoader view) {
        return (EncryptionQueueController) view.getNamespace().get("queueController");
    }

    private static Label generatedPassphrase(FXMLLoader view) {
        return (Label) find(view, "#generatedPassphrase");
    }

    private static String hint(FXMLLoader view) {
        return hintLabel(view).getText();
    }

    private static Label hintLabel(FXMLLoader view) {
        return (Label) find(view, ".hint");
    }

    private static void enterPassphrase(FXMLLoader view) {
        passphraseInputs(view).forEach(input -> input.setText(PASSPHRASE));
    }

    private static void assertPassphraseCleared(FXMLLoader view) {
        assertTrue(passphraseInputs(view).stream().allMatch(field -> field.getText().isEmpty()));
    }

    private static List<TextField> passphraseInputs(FXMLLoader view) {
        return view.<Parent>getRoot().lookupAll(".password-field").stream().map(TextField.class::cast).toList();
    }
}
