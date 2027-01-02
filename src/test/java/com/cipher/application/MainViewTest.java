package com.cipher.application;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.SilentSettings;
import com.cipher.ui.AudioDevice;
import com.cipher.ui.Screen;
import java.nio.file.Path;
import java.util.List;
import javafx.beans.binding.Bindings;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@ExtendWith(FxToolkitExtension.class)
class MainViewTest {

    @TempDir
    private Path directory;
    private CompositionRoot components;
    private MainView view;

    @BeforeEach
    void createView() throws Exception {
        SilentSettings.saveTo(directory);
        FxToolkit.run(() -> {
            components = new CompositionRoot(new Stage(), directory, new AudioDevice());
            view = new MainView(components.viewLoader(), 1180, 800);
        });
    }

    @AfterEach
    void stopRunner() {
        components.runner().close();
    }

    @Test
    void preparationCreatesAllScreensOfWhichOneIsShown() throws Exception {
        ObservableList<Node> screens = FxToolkit.call(() -> {
            view.prepare();
            return screensOf(view.root()).getChildren();
        });
        FxToolkit.await(() -> Bindings.size(screens).isEqualTo(Screen.values().length));

        FxToolkit.run(() -> {
            view.shell().show(Screen.INSPECT);

            assertEquals(List.of(screens.get(Screen.INSPECT.ordinal())),
                    screens.stream().filter(Node::isVisible).toList());
        });
    }

    @Test
    void missingScreenIsCreatedWhenItIsShown() throws Exception {
        FxToolkit.run(() -> {
            view.shell().show(Screen.SETTINGS);
            List<Node> screens = screensOf(view.release()).getChildren();
            assertEquals(1, screens.size());

            view.shell().show(Screen.ENCRYPT);

            assertEquals(List.of(false, true), screens.stream().map(Node::isVisible).toList());
        });
    }

    @Test
    void releasedViewBelongsToNoScene() throws Exception {
        FxToolkit.run(() -> assertNull(view.release().getScene()));
    }

    private static Pane screensOf(Parent root) {
        return (Pane) ((BorderPane) root).getCenter();
    }
}
