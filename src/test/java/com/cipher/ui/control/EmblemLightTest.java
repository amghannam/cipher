package com.cipher.ui.control;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import javafx.geometry.Bounds;
import javafx.scene.shape.SVGPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FxToolkitExtension.class)
class EmblemLightTest {

    private static final double STROKE_TOLERANCE = 3; // Half of the line is outside of the area.

    @ParameterizedTest
    @CsvSource({"640, 740", "500, 578", "300, 700"})
    void outlineCoversTheWholeArea(double width, double height) throws Exception {
        Bounds covered = FxToolkit.call(() -> {
            var light = new EmblemLight();
            light.resize(width, height);
            light.layout();
            return outlineOf(light).getBoundsInParent();
        });

        assertEquals(0, covered.getMinX(), STROKE_TOLERANCE);
        assertEquals(0, covered.getMinY(), STROKE_TOLERANCE);
        assertEquals(width, covered.getMaxX(), STROKE_TOLERANCE);
        assertEquals(height, covered.getMaxY(), STROKE_TOLERANCE);
    }

    @Test
    void lightIsOutsideOfTheOutlineAtBothEnds() throws Exception {
        FxToolkit.run(() -> {
            var light = new EmblemLight();
            var outline = outlineOf(light);
            double length = outline.getStrokeDashArray().getFirst();

            assertEquals(length, outline.getStrokeDashOffset());
            light.positionProperty().set(1);
            assertEquals(-EmblemPart.RING_PERIMETER, outline.getStrokeDashOffset());
        });
    }

    @Test
    void outlineIsOnlyDrawnWhileTheLightTravels() throws Exception {
        FxToolkit.run(() -> {
            var light = new EmblemLight();
            var outline = outlineOf(light);

            assertFalse(outline.isVisible());
            light.positionProperty().set(0.5);
            assertTrue(outline.isVisible());
            light.positionProperty().set(1);
            assertFalse(outline.isVisible());
        });
    }

    @Test
    void perimeterAndBoundsMatchTheRing() throws Exception {
        Bounds ring = FxToolkit.call(() -> {
            var outline = new SVGPath();
            outline.setContent(EmblemPart.RING.outline());
            return outline.getLayoutBounds();
        });

        assertEquals(EmblemPart.RING_BOUNDS.getMinX(), ring.getMinX(), 0.01);
        assertEquals(EmblemPart.RING_BOUNDS.getMinY(), ring.getMinY(), 0.01);
        assertEquals(EmblemPart.RING_BOUNDS.getWidth(), ring.getWidth(), 0.01);
        assertEquals(EmblemPart.RING_BOUNDS.getHeight(), ring.getHeight(), 0.01);
        double perimeter = perimeterOf(EmblemPart.RING.outline());
        assertTrue(perimeter <= EmblemPart.RING_PERIMETER && perimeter > EmblemPart.RING_PERIMETER - 2,
                "The perimeter is " + perimeter);
    }

    private static SVGPath outlineOf(EmblemLight light) {
        return (SVGPath) light.getChildrenUnmodifiable().getFirst();
    }

    /**
     * Adds up the distances between the corners of a closed outline that consists of straight lines only.
     */
    private static double perimeterOf(String outline) {
        String[] corners = outline.replaceAll("[MLZ]", "").trim().split("\\s+");
        double perimeter = 0;
        for (int i = 0; i < corners.length; i++) {
            String[] from = corners[i].split(",");
            String[] to = corners[(i + 1) % corners.length].split(",");
            perimeter += Math.hypot(Double.parseDouble(to[0]) - Double.parseDouble(from[0]),
                    Double.parseDouble(to[1]) - Double.parseDouble(from[1]));
        }

        return perimeter;
    }
}
