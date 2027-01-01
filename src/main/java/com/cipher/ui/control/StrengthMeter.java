package com.cipher.ui.control;

import com.cipher.crypto.PassphraseStrength;
import javafx.css.PseudoClass;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.stream.IntStream;

/**
 * Shows a passphrase strength rating as a row of segments and as text.
 */
public final class StrengthMeter extends HBox {

    private static final PseudoClass FILLED = PseudoClass.getPseudoClass("filled");

    private final Region[] segments;
    private final Label rating = new Label();

    /**
     * Creates a meter without a rating.
     */
    public StrengthMeter() {
        segments = IntStream.range(0, PassphraseStrength.values().length)
                .mapToObj(_ -> new Region())
                .toArray(Region[]::new);
        for (Region segment : segments) {
            segment.getStyleClass().add("strength-segment");
            HBox.setHgrow(segment, Priority.ALWAYS);
        }

        rating.getStyleClass().add("strength-rating");
        getChildren().addAll(segments);
        getChildren().add(rating);
        getStyleClass().add("strength-meter");
        clear();
    }

    /**
     * Shows a rating.
     *
     * @param strength the rating
     */
    public void show(PassphraseStrength strength) {
        Tone tone = switch (strength) {
            case WEAK -> Tone.ERROR;
            case FAIR -> Tone.WARNING;
            case GOOD, STRONG -> Tone.SUCCESS;
        };
        fill(strength.ordinal() + 1, tone);
        rating.setText(strength.displayName());
    }

    /**
     * Removes the rating.
     */
    public void clear() {
        fill(0, Tone.NEUTRAL);
        rating.setText("Not rated");
    }

    private void fill(int count, Tone tone) {
        tone.applyTo(this);
        for (int i = 0; i < segments.length; i++) {
            segments[i].pseudoClassStateChanged(FILLED, i < count);
        }
    }
}
