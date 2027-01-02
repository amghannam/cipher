package com.cipher.application;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.SilentSettings;
import com.cipher.config.SettingsStore;
import com.cipher.ui.AudioDevice;
import com.cipher.ui.ContainerSelectionController;
import com.cipher.ui.EncryptionQueueController;
import com.cipher.ui.LoginController;
import com.cipher.ui.ShellController;
import com.cipher.ui.control.DirectoryField;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises the real views, controllers, and services together.
 */
@ExtendWith(FxToolkitExtension.class)
class UserInterfaceIntegrationTest {

    private static final String PASSPHRASE = "copper lantern orbit";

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
            var queue = queueOf(view);
            var name = (TextField) view.getNamespace().get("nameField");
            var destination = (DirectoryField) view.getNamespace().get("directoryField");
            queue.add(List.of(source));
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
            assertFalse(button(view).isDisabled());
            assertDoesNotThrow(() -> Files.delete(destination));

            button(view).fire();

            assertEquals("Select an existing destination folder.", hint(view));
            assertFalse(components.context().operations().isBusy());
        });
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

            assertEquals("Not saved: enter an existing folder for decrypted files, or leave the field empty",
                    ((Label) view.getNamespace().get("status")).getText());
        });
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

    private Path writeNotes() throws IOException {
        return Files.writeString(directory.resolve("notes.txt"), "private");
    }

    private FXMLLoader loadWithQueuedFile() throws Exception {
        Path source = writeNotes();
        FXMLLoader view = load("/fxml/encrypt.fxml");
        var queue = queueOf(view);
        FxToolkit.run(() -> queue.add(List.of(source)));
        Label hint = FxToolkit.call(() -> hintLabel(view));
        FxToolkit.await(() -> hint.textProperty().map(text -> text.startsWith("Enter a passphrase")));
        return view;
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
        FXMLLoader view = FxToolkit.call(() -> {
            shell.<ShellController>getController().openContainer(container);
            return shell;
        });
        Parent decryptView = FxToolkit.call(() -> (Parent) view.getNamespace().get("decryptView"));
        FxToolkit.run(() -> ((TextField) decryptView.lookup(".password-field")).setText(PASSPHRASE));
        performOperation((Button) FxToolkit.call(() -> decryptView.lookup(".primary-button")));
    }

    private void performOperation(FXMLLoader view) throws Exception {
        performOperation(FxToolkit.call(() -> button(view)));
    }

    private void performOperation(Button button) throws Exception {
        FxToolkit.await(() -> button.disabledProperty().map(disabled -> !disabled));
        FxToolkit.run(button::fire);
        FxToolkit.await(() -> components.context().operations().activeProperty().isNull());
        assertFalse(FxToolkit.call(() -> components.context().operations().isBusy()));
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
