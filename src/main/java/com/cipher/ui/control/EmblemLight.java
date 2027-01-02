package com.cipher.ui.control;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.layout.Region;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Scale;

/**
 * A light that can travel once along the outline of the ring. It matches an {@link Emblem} of the same size that shows
 * {@link EmblemPart#RING}, and the style sheet defines its color.
 */
public final class EmblemLight extends Region {

    private static final double LENGTH = 60;
    private static final double WIDTH = 2; // In pixels, unlike the length, which grows with the ring.

    private final DoubleProperty position = new SimpleDoubleProperty(this, "position");
    private final SVGPath outline = new SVGPath();
    private final Scale scale = new Scale();

    /**
     * Creates a light in its initial position, in which it is invisible.
     */
    public EmblemLight() {
        outline.setContent(EmblemPart.RING.outline());
        outline.getStyleClass().add("light");
        outline.setManaged(false);
        outline.getTransforms().add(scale);
        outline.getStrokeDashArray().setAll(LENGTH, EmblemPart.RING_PERIMETER);
        outline.strokeDashOffsetProperty().bind(
                position.multiply(-(LENGTH + EmblemPart.RING_PERIMETER)).add(LENGTH));
        // Otherwise, drawing anything nearby would also process the outline while the light is at rest.
        outline.visibleProperty().bind(position.greaterThan(0).and(position.lessThan(1)));
        getChildren().add(outline);
    }

    /**
     * Returns the progress of the light from 0 to 1. It is invisible at both ends, and emerges from the start of the
     * outline and disappears at its end in between.
     *
     * @return the position
     */
    public DoubleProperty positionProperty() {
        return position;
    }

    /**
     * Stretches the outline over the whole area, as a region does with its shape.
     */
    @Override
    protected void layoutChildren() {
        double left = EmblemPart.RING_BOUNDS.getMinX();
        double top = EmblemPart.RING_BOUNDS.getMinY();
        scale.setX(getWidth() / EmblemPart.RING_BOUNDS.getWidth());
        scale.setY(getHeight() / EmblemPart.RING_BOUNDS.getHeight());
        outline.setLayoutX(-left * scale.getX());
        outline.setLayoutY(-top * scale.getY());
        outline.setStrokeWidth(WIDTH / scale.getX());
    }
}
