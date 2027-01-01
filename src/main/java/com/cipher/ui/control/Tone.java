package com.cipher.ui.control;

import javafx.css.PseudoClass;
import javafx.scene.Node;

import java.util.Locale;

/**
 * The meaning that a status conveys. Every tone has both a color and a distinct symbol, so that no status depends on
 * color alone.
 */
public enum Tone {

    /**
     * Nothing has been determined, or no action is needed.
     */
    NEUTRAL,

    /**
     * Work is in progress.
     */
    ACTIVE,

    /**
     * Something succeeded or is confirmed.
     */
    SUCCESS,

    /**
     * Something deserves attention but is not a failure.
     */
    WARNING,

    /**
     * Something failed or is invalid.
     */
    ERROR;

    private final PseudoClass pseudoClass = PseudoClass.getPseudoClass(name().toLowerCase(Locale.ROOT));

    /**
     * Gives a node this tone and removes every other tone from it.
     *
     * @param node the node to style
     */
    void applyTo(Node node) {
        for (Tone tone : values()) {
            node.pseudoClassStateChanged(tone.pseudoClass, tone == this);
        }
    }
}
