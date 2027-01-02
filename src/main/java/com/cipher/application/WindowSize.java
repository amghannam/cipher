package com.cipher.application;

import javafx.geometry.Rectangle2D;
import javafx.stage.Stage;

/**
 * Keeps the main window within the screen. Laptops with enlarged text often have less room than it prefers.
 */
final class WindowSize {

    private static final double MINIMUM_WIDTH = 1040;
    private static final double MINIMUM_HEIGHT = 700;
    private static final double FRAME_ALLOWANCE = 40; // The real size of the frame is unknown until the window shows.

    private WindowSize() {
        // Prevents instantiation because the window itself holds the state.
    }

    /**
     * Limits the size of a window that is not showing yet.
     *
     * @param stage     the window, which already has a scene
     * @param available the part of the screen that windows can use
     */
    static void limit(Stage stage, Rectangle2D available) {
        stage.setMinWidth(Math.min(MINIMUM_WIDTH, available.getWidth()));
        stage.setMinHeight(Math.min(MINIMUM_HEIGHT, available.getHeight()));
        if (stage.getScene().getWidth() + FRAME_ALLOWANCE > available.getWidth()) {
            stage.setWidth(available.getWidth());
        }

        if (stage.getScene().getHeight() + FRAME_ALLOWANCE > available.getHeight()) {
            stage.setHeight(available.getHeight());
        }
    }
}
