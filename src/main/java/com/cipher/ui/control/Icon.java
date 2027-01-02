package com.cipher.ui.control;

import javafx.scene.layout.Region;

/**
 * A symbol whose shape the style sheet defines.
 */
public final class Icon extends Region {

    /**
     * Creates an icon.
     *
     * @param name the name of the symbol in the style sheet, without its prefix
     */
    public Icon(String name) {
        show(name);
    }

    /**
     * Changes the symbol.
     *
     * @param name the name of the symbol in the style sheet, without its prefix
     */
    public void show(String name) {
        getStyleClass().setAll("icon", "icon-" + name);
    }
}
