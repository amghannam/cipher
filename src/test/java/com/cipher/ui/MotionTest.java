package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.ui.control.EmblemLight;
import java.lang.ref.WeakReference;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@ExtendWith(FxToolkitExtension.class)
class MotionTest {

    private static final int COLLECTION_ATTEMPTS = 50;

    private Stage stage;

    @BeforeEach
    void showWindow() throws Exception {
        FxToolkit.run(() -> {
            stage = new Stage();
            stage.setScene(new Scene(new Pane(), 100, 100));
            stage.show();
        });
    }

    @AfterEach
    void closeWindow() throws Exception {
        FxToolkit.run(stage::close);
    }

    @Test
    void enteringNodeEndsOpaqueAndInPlace() throws Exception {
        Node node = FxToolkit.call(() -> {
            Node entering = show(new Region(), Motion::enter);
            assertEquals(0, entering.getOpacity()); // Checked here because the next frame may already brighten it.
            return entering;
        });

        FxToolkit.await(() -> node.opacityProperty().map(opacity -> opacity.doubleValue() == 1));

        assertEquals(0, FxToolkit.call(node::getTranslateY));
    }

    @Test
    void shakenNodeReturnsToItsPlace() throws Exception {
        Node node = FxToolkit.call(() -> show(new Region(), Motion::shake));

        FxToolkit.await(() -> node.translateXProperty().map(offset -> offset.doubleValue() != 0));
        FxToolkit.await(() -> node.translateXProperty().map(offset -> offset.doubleValue() == 0));
    }

    @Test
    void ambientAnimationDoesNotKeepRemovedViewInMemory() throws Exception {
        var removed = new WeakReference<>(FxToolkit.call(() -> show(new EmblemLight(), Motion::circle)));
        FxToolkit.await(() -> removed.get().positionProperty().map(position -> position.doubleValue() > 0));

        FxToolkit.run(() -> stage.getScene().setRoot(new Pane()));
        for (int i = 0; i < COLLECTION_ATTEMPTS && removed.get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }

        assertNull(removed.get());
    }

    private <T extends Node> T show(T node, Consumer<? super T> motion) {
        motion.accept(node);
        ((Pane) stage.getScene().getRoot()).getChildren().add(node);
        return node;
    }
}
