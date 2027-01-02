package com.cipher.ui;

import com.cipher.FxToolkitExtension;
import com.cipher.exception.LeftoverContents;
import com.cipher.operation.LeftoverOutput;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Pane;
import javafx.scene.robot.Robot;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FxToolkitExtension.class)
class DialogsTest {

    private static final String ACTION = "Replace";

    @Test
    void enterKeyKeepsCurrentState() throws Exception {
        assertFalse(confirm(_ -> new Robot().keyType(KeyCode.ENTER)));
    }

    @Test
    void actionButtonConfirms() throws Exception {
        assertTrue(confirm(dialog -> dialog.getRoot().lookupAll(".button").stream()
                .map(Button.class::cast)
                .filter(button -> button.getText().equals(ACTION))
                .forEach(Button::fire)));
    }

    @Test
    void fileBrowserStartsInItsListAndReturnsNothingWhenClosed() throws Exception {
        var listFocused = new CompletableFuture<Boolean>();

        List<Path> selected = answer(Dialogs::selectFiles, dialog -> {
            listFocused.complete(dialog.getFocusOwner() instanceof EntryTable<?>);
            dialog.getWindow().hide();
        });

        assertTrue(listFocused.get(10, TimeUnit.SECONDS));
        assertEquals(List.of(), selected);
    }

    @Test
    void remainingTemporaryOutputCanBeCopied() throws Exception {
        var shown = new CompletableFuture<String>();
        var leftover = new LeftoverOutput(Path.of("rest.partial"), LeftoverContents.DECRYPTED);

        answer(dialogs -> {
            dialogs.showLeftover(leftover);
            return true;
        }, dialog -> {
            shown.complete(((TextField) dialog.getRoot().lookup(".text-field")).getText());
            dialog.getWindow().hide();
        });

        assertEquals("rest.partial", shown.get(10, TimeUnit.SECONDS));
    }

    private static boolean confirm(Consumer<Scene> response) throws Exception {
        return answer(dialogs -> dialogs.confirm("Replace it?", "It will be lost.", ACTION), response);
    }

    private static <T> T answer(Function<Dialogs, T> question, Consumer<Scene> response) throws Exception {
        var answer = new CompletableFuture<T>();
        Platform.runLater(() -> {
            var owner = new Stage();
            owner.setScene(new Scene(new Pane()));
            owner.show();
            Platform.runLater(() -> response.accept(dialogOwnedBy(owner))); // Runs while the dialog blocks.
            answer.complete(question.apply(new Dialogs(owner)));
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
