package com.cipher.ui;

import java.util.List;
import javafx.application.ColorScheme;
import javafx.scene.Node;
import javafx.scene.Scene;

/**
 * The appearance that all windows share.
 */
public final class Theme {

    private static final String STYLE_SHEET = "/css/cipher.css";

    private Theme() {
        // Prevents instantiation because the windows themselves hold the state.
    }

    /**
     * Applies the theme to a window.
     *
     * @param scene       the contents of the window
     * @param styleSheets the style sheets of the scene, or of the root that brings its own
     */
    public static void apply(Scene scene, List<String> styleSheets) {
        styleSheets.add(Theme.class.getResource(STYLE_SHEET).toExternalForm());
        scene.getPreferences().setColorScheme(ColorScheme.DARK);
    }

    /**
     * Applies the styles of a view at once. Until then, the contents of scroll panes are not attached to the view and
     * cannot receive focus.
     *
     * @param view the view, which must be part of a scene
     */
    public static void makeFocusable(Node view) {
        view.applyCss();
    }
}
