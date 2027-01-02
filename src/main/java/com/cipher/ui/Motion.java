package com.cipher.ui;

import com.cipher.ui.control.EmblemLight;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.Window;
import javafx.util.Duration;

/**
 * The restrained animations of the interface. Nothing moves if the operating system asks for reduced motion.
 * Transitions between control states are defined in the style sheet, and {@link StartupPane} contains the startup
 * animation.
 */
public final class Motion {

    private static final Duration REVEAL = Duration.millis(320);
    private static final Duration FADE_OUT = Duration.millis(450);
    private static final Duration ENTRANCE = Duration.millis(750);
    private static final Duration CIRCUIT_DELAY = Duration.seconds(3);
    private static final Duration CIRCUIT = Duration.seconds(1.6);
    private static final Duration CIRCUIT_INTERVAL = Duration.seconds(15);
    private static final Duration HALF_BLINK = Duration.millis(530);
    private static final double ENTRANCE_OFFSET = 28;
    private static final double SHAKE_OFFSET = 9;

    private Motion() {
        // Prevents instantiation because animations keep their state in the animated nodes.
    }

    /**
     * Fades in a node that has just become visible.
     *
     * @param node the node
     */
    public static void fadeIn(Node node) {
        slideIn(node, 0, 0);
    }

    /**
     * Fades in a node that has just become visible while it moves into place.
     *
     * @param node    the node
     * @param offsetX the horizontal distance from which the node arrives
     * @param offsetY the vertical distance from which the node arrives
     */
    static void slideIn(Node node, double offsetX, double offsetY) {
        if (!isReduced()) {
            replaceReveal(node, createReveal(node, REVEAL, offsetX, offsetY)).play();
        }
    }

    /**
     * Fades out a node that is about to be replaced.
     *
     * @param node the node
     * @param next the action that replaces the node, which runs at once if motion is reduced
     */
    public static void fadeOut(Node node, Runnable next) {
        if (isReduced()) {
            next.run();
            return;
        }

        var fade = new Timeline(
                new KeyFrame(FADE_OUT, new KeyValue(node.opacityProperty(), 0, Interpolator.EASE_BOTH)));
        fade.setOnFinished(_ -> next.run());
        replaceReveal(node, fade).play();
    }

    /**
     * Lets a node rise into place as soon as its window is showing.
     *
     * @param node the node
     */
    static void enter(Node node) {
        if (!isReduced()) {
            playWhileShowing(node, createReveal(node, ENTRANCE, 0, ENTRANCE_OFFSET));
        }
    }

    /**
     * Sends a light around the emblem at regular intervals for as long as its window is showing. Nothing has to be
     * drawn in between, so the animation can use the full frame rate without straining the processor. The first round
     * waits until the login screen has settled and the main view has been prepared, because neither would leave enough
     * time for a smooth movement.
     *
     * @param light the light, which stays invisible if motion is reduced
     */
    static void circle(EmblemLight light) {
        if (isReduced()) {
            return;
        }

        var circling = new Timeline(
                new KeyFrame(CIRCUIT_DELAY, new KeyValue(light.positionProperty(), 0)),
                new KeyFrame(CIRCUIT_DELAY.add(CIRCUIT),
                        new KeyValue(light.positionProperty(), 1, Interpolator.EASE_BOTH)),
                new KeyFrame(CIRCUIT_INTERVAL));
        repeatWhileShowing(light, circling);
    }

    /**
     * Flashes a cursor for as long as its window is showing. The cursor stays visible if motion is reduced.
     *
     * @param node   the node that contains the cursor
     * @param cursor the state in which the style sheet shows the cursor
     */
    static void blink(Node node, PseudoClass cursor) {
        node.pseudoClassStateChanged(cursor, true);
        if (isReduced()) {
            return;
        }

        var blink = new Timeline(
                new KeyFrame(Duration.ZERO, _ -> node.pseudoClassStateChanged(cursor, true)),
                new KeyFrame(HALF_BLINK, _ -> node.pseudoClassStateChanged(cursor, false)),
                new KeyFrame(HALF_BLINK.multiply(2)));
        repeatWhileShowing(node, blink);
    }

    /**
     * Briefly shakes a node whose input was rejected.
     *
     * @param node the node
     */
    static void shake(Node node) {
        if (isReduced()) {
            return;
        }

        new Timeline(
                offset(node, 0, 0),
                offset(node, 60, -SHAKE_OFFSET),
                offset(node, 140, SHAKE_OFFSET),
                offset(node, 220, -SHAKE_OFFSET / 2),
                offset(node, 300, SHAKE_OFFSET / 4),
                offset(node, 360, 0)).play();
    }

    /**
     * Plays an animation as soon as the window of a node is showing. It stops with its window or view, because a
     * running animation would keep a removed view in memory.
     *
     * @param node      the node
     * @param animation the animation
     */
    static void playWhileShowing(Node node, Animation animation) {
        node.sceneProperty().flatMap(Scene::windowProperty).flatMap(Window::showingProperty).orElse(false)
                .subscribe(showing -> {
                    if (showing) {
                        animation.play();
                    } else {
                        animation.stop();
                    }
                });
    }

    /**
     * Returns whether the operating system asks for reduced motion.
     *
     * @return {@code true} if nothing should move
     */
    static boolean isReduced() {
        return Platform.getPreferences().isReducedMotion();
    }

    private static void repeatWhileShowing(Node node, Animation animation) {
        animation.setCycleCount(Animation.INDEFINITE);
        playWhileShowing(node, animation);
    }

    private static Timeline createReveal(Node node, Duration duration, double offsetX, double offsetY) {
        node.setOpacity(0);
        return new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(node.opacityProperty(), 0),
                        new KeyValue(node.translateXProperty(), offsetX),
                        new KeyValue(node.translateYProperty(), offsetY)),
                new KeyFrame(duration,
                        new KeyValue(node.opacityProperty(), 1, Interpolator.EASE_OUT),
                        new KeyValue(node.translateXProperty(), 0, Interpolator.EASE_OUT),
                        new KeyValue(node.translateYProperty(), 0, Interpolator.EASE_OUT)));
    }

    /**
     * Stops an unfinished reveal of the same node, because two animations would compete for its opacity.
     */
    private static Animation replaceReveal(Node node, Animation animation) {
        if (node.getProperties().put(Motion.class, animation) instanceof Animation previous) {
            previous.stop();
        }

        return animation;
    }

    private static KeyFrame offset(Node node, double millis, double offset) {
        return new KeyFrame(Duration.millis(millis), new KeyValue(node.translateXProperty(), offset));
    }
}
