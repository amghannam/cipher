package com.cipher.ui.control;

import javafx.scene.control.Label;
import javafx.scene.layout.Region;

/**
 * A short status text with a symbol that matches its tone.
 */
public final class StatusLabel extends Label {

    /**
     * Creates an empty neutral status.
     */
    public StatusLabel() {
        Region symbol = new Region();
        symbol.getStyleClass().add("status-symbol");
        setGraphic(symbol);
        getStyleClass().add("status-label");
        Tone.NEUTRAL.applyTo(this);
    }

    /**
     * Changes the status.
     *
     * @param tone the meaning of the status
     * @param text the status text
     */
    public void show(Tone tone, String text) {
        tone.applyTo(this);
        setText(text);
    }
}
