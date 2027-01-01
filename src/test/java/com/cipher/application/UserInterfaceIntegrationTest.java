package com.cipher.application;

import com.cipher.FxToolkit;
import com.cipher.config.SettingsStore;
import com.cipher.ui.AudioDevice;
import com.cipher.ui.ContainerSelectionController;
import com.cipher.ui.EncryptionQueueController;
import com.cipher.ui.LoginController;
import com.cipher.ui.ShellController;
import com.cipher.ui.control.DirectoryField;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises the real views, controllers, and services together.
 */
class UserInterfaceIntegrationTest {

    private static final String PASSPHRASE = "copper lantern orbit";

    @TempDir
    private Path directory;
    private CompositionRoot components;

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        FxToolkit.start();
    }

    @BeforeEach
    void createComponents() throws Exception {
        Files.createDirectories(directory.resolve("config"));
        Files.writeString(directory.resolve("config/settings.json"), "{\"sounds\": {\"enabled\": false}}");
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
        Path source = Files.writeString(directory.resolve("notes.txt"), "private");
        FXMLLoader view = load("/fxml/encrypt.fxml");

        FxToolkit.run(() -> {
            var queue = (EncryptionQueueController) view.getNamespace().get("queueController");
            var name = (TextField) view.getNamespace().get("nameField");
            var destination = (DirectoryField) view.getNamespace().get("directoryField");
            queue.add(List.of(source));
            passphraseInputs(view).forEach(input -> input.setText(PASSPHRASE));
            name.setText("Other");
            destination.textProperty().set("Elsewhere");

            reset(view.getRoot());

            assertTrue(passphraseInputs(view).stream().allMatch(field -> field.getText().isEmpty()));
            assertEquals("notes", name.getText());
            assertEquals(directory.toString(), destination.textProperty().get());
            assertEquals(List.of(source), queue.paths());
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"/fxml/decrypt.fxml", "/fxml/inspect.fxml"})
    void resettingDeselectsContainer(String resource) throws Exception {
        Path container = directory.resolve("sample.cph");
        Files.copy(Path.of("src/test/resources/containers/sample-v1.cph"), container);
        FXMLLoader view = load(resource);
        var selection = (ContainerSelectionController) view.getNamespace().get("selectionController");
        FxToolkit.run(() -> selection.select(container));
        FxToolkit.await(() -> selection.inspectionProperty().isNotNull());

        FxToolkit.run(() -> {
            passphraseInputs(view).forEach(input -> input.setText(PASSPHRASE));
            reset(view.getRoot());

            assertTrue(selection.validContainer().isEmpty());
            assertTrue(passphraseInputs(view).stream().allMatch(field -> field.getText().isEmpty()));
            assertEquals("Select a valid container to continue.", hint(view));
            if (view.getNamespace().get("directoryField") instanceof DirectoryField destination) {
                assertEquals("", destination.textProperty().get());
            }
        });
    }

    @Test
    void turningOffStartupAnimationIsSaved() throws Exception {
        FXMLLoader view = load("/fxml/settings.fxml");

        FxToolkit.run(() -> {
            var startupAnimation = (CheckBox) view.getNamespace().get("startupAnimation");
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
            ((CheckBox) view.getNamespace().get("startupAnimation")).fire();
            assertEquals("Saved: startup animation turned off", status.getText());
            ((CheckBox) view.getNamespace().get("soundsEnabled")).fire();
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
            var exit = (Button) view.<Parent>getRoot().lookup(".quiet-button");
            assertFalse(exit.isDisabled());
            exit.fire();
        });

        assertTrue(exited.get());
    }

    private Path encryptThroughInterface() throws Exception {
        Path source = Files.writeString(directory.resolve("notes.txt"), "private");
        Files.createDirectory(directory.resolve("notes")); // Forces a numbered name for the restored folder.
        FXMLLoader view = load("/fxml/encrypt.fxml");
        FxToolkit.run(() -> {
            var queue = (EncryptionQueueController) view.getNamespace().get("queueController");
            queue.add(List.of(source));
            passphraseInputs(view).forEach(input -> input.setText(PASSPHRASE));
        });

        performOperation(view);

        FxToolkit.run(() -> assertTrue(passphraseInputs(view).stream().allMatch(field -> field.getText().isEmpty())));
        Path container = directory.resolve("notes.cph");
        assertTrue(Files.isRegularFile(container));
        return container;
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
            Parent root = view.getRoot();
            new Scene(root);
            root.applyCss();
            root.layout();
            return view;
        });
    }

    private static Button button(FXMLLoader view) {
        return (Button) view.<Parent>getRoot().lookup(".primary-button");
    }

    private static void reset(Parent view) {
        ((Button) view.lookup("#resetButton")).fire();
    }

    private static String hint(FXMLLoader view) {
        return ((Label) view.<Parent>getRoot().lookup(".hint")).getText();
    }

    private static List<TextField> passphraseInputs(FXMLLoader view) {
        return view.<Parent>getRoot().lookupAll(".password-field").stream().map(TextField.class::cast).toList();
    }
}
