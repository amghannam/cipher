package com.cipher.ui;

import com.cipher.FxToolkit;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Pane;
import javafx.scene.robot.Robot;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DialogsTest {

    private static final String ACTION = "Replace";

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        FxToolkit.start();
    }

    @Test
    void enterKeyKeepsCurrentState() throws Exception {
        assertFalse(answer(_ -> new Robot().keyType(KeyCode.ENTER)));
    }

    @Test
    void actionButtonConfirms() throws Exception {
        assertTrue(answer(dialog -> dialog.getRoot().lookupAll(".button").stream()
                .map(Button.class::cast)
                .filter(button -> button.getText().equals(ACTION))
                .forEach(Button::fire)));
    }

    @Test
    void fileBrowserStartsInItsListAndReturnsNothingWhenClosed() throws Exception {
        CompletableFuture<Boolean> listFocused = new CompletableFuture<>();
        CompletableFuture<List<Path>> selected = new CompletableFuture<>();

        Platform.runLater(() -> {
            Stage owner = new Stage();
            owner.setScene(new Scene(new Pane()));
            owner.show();
            Platform.runLater(() -> {
                Scene dialog = dialogOwnedBy(owner);
                listFocused.complete(dialog.getFocusOwner() instanceof FolderTable);
                dialog.getWindow().hide();
            });
            selected.complete(new Dialogs(owner).selectFiles());
            owner.close();
        });

        assertTrue(listFocused.get(10, TimeUnit.SECONDS));
        assertEquals(List.of(), selected.get(10, TimeUnit.SECONDS));
    }

    private static boolean answer(Consumer<Scene> response) throws Exception {
        CompletableFuture<Boolean> answer = new CompletableFuture<>();
        Platform.runLater(() -> {
            Stage owner = new Stage();
            owner.setScene(new Scene(new Pane()));
            owner.show();
            Platform.runLater(() -> response.accept(dialogOwnedBy(owner))); // Runs while the dialog blocks.
            answer.complete(new Dialogs(owner).confirm("Replace it?", "It will be lost.", ACTION));
            owner.close();
        });
        return answer.get(10, TimeUnit.SECONDS);
    }

    private static Scene dialogOwnedBy(Stage owner) {
        return Window.getWindows().stream()
                .filter(window -> window instanceof Stage stage && stage.getOwner() == owner)
                .map(Window::getScene)
                .findFirst()
                .orElseThrow();
    }
}
