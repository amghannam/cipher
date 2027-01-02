package com.cipher.ui.control;

import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;

/**
 * The parts of the emblem, drawn in an area of 100 by 100 units.
 */
public enum EmblemPart {

    /**
     * The open ring.
     */
    RING("M50,6 L88.1,28 L88.1,39 L76,39 L76,35 L50,20 L24,35 L24,65 L50,80 L76,65 L76,61 L88.1,61 L88.1,72 L50,94 "
            + "L11.9,72 L11.9,28 Z"),

    /**
     * The key in the opening of the ring.
     */
    KEY("M50,35 L61.5,46.5 L88.1,46.5 L88.1,53.5 L61.5,53.5 L50,65 L35,50 Z"),

    /**
     * The ring with its key.
     */
    ALL(RING.outline + " " + KEY.outline);

    /**
     * The length of the outline of the ring, rounded up.
     */
    public static final double RING_PERIMETER = 425;

    /**
     * The area that the ring covers.
     */
    static final Bounds RING_BOUNDS = new BoundingBox(11.9, 6, 76.2, 88);

    private final String outline;

    EmblemPart(String outline) {
        this.outline = outline;
    }

    /**
     * Returns the shape of this part.
     *
     * @return the outline as an SVG path
     */
    public String outline() {
        return outline;
    }
}
