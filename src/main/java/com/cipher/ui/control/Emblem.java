package com.cipher.ui.control;

import javafx.beans.NamedArg;
import javafx.scene.layout.Region;
import javafx.scene.shape.SVGPath;

/**
 * The emblem of the application, whose color and size the style sheet defines.
 */
public final class Emblem extends Region {

    /**
     * Creates the emblem.
     *
     * @param part the part to show
     */
    public Emblem(@NamedArg("part") EmblemPart part) {
        var outline = new SVGPath();
        outline.setContent(part.outline());
        setShape(outline);
    }
}
