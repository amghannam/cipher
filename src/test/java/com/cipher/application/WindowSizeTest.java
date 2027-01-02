package com.cipher.application;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(FxToolkitExtension.class)
class WindowSizeTest {

    private static final int WIDTH = 1180;
    private static final int HEIGHT = 800;

    @Test
    void windowFitsOnSmallScreen() throws Exception {
        assertEquals(new Rectangle2D(0, 0, 1000, 672), sizeOn(new Rectangle2D(0, 0, 1000, 672)));
    }

    @Test
    void onlyExcessiveSideIsLimited() throws Exception {
        assertEquals(new Rectangle2D(0, 0, WIDTH, 672), sizeOn(new Rectangle2D(0, 0, 1280, 672)));
    }

    @Test
    void windowKeepsPreferredSizeOnLargeScreen() throws Exception {
        assertEquals(new Rectangle2D(0, 0, WIDTH, HEIGHT), sizeOn(new Rectangle2D(0, 0, 1920, 1040)));
    }

    /**
     * Returns the size that a window gets when it is shown.
     */
    private static Rectangle2D sizeOn(Rectangle2D available) throws Exception {
        return FxToolkit.call(() -> {
            var stage = new Stage();
            stage.setScene(new Scene(new Pane(), WIDTH, HEIGHT));
            WindowSize.limit(stage, available);
            stage.show();
            var size = new Rectangle2D(0, 0, stage.getWidth(), stage.getHeight());
            stage.close();
            return size;
        });
    }
}
