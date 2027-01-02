package com.cipher.ui;

import com.cipher.ui.control.EmblemPart;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

/**
 * The animation and sound that introduce the application: the ring of the logo is drawn, the key slides into it, and
 * the name is decoded. The ring finally grows into the emblem of the login screen, which can then replace this pane
 * unnoticed.
 *
 * <p>The soundtrack was composed for the times in this class, so both have to be changed together.
 */
public final class StartupPane extends BorderPane {

    private static final Phase TRACE = new Phase(250, 1450, Interpolator.EASE_BOTH);
    private static final Phase FILL = new Phase(1250, 1700, Interpolator.EASE_OUT);
    private static final Phase INSERT_KEY = new Phase(1550, 2150, Interpolator.ofSpline(0.2, 0.8, 0.2, 1));
    private static final Phase FLASH = new Phase(2100, 2600, Interpolator.EASE_OUT);
    private static final Phase SHOW_CAPTION = new Phase(2950, 3400, Interpolator.EASE_OUT);
    private static final Duration INTRODUCTION = Duration.millis(3800);

    private static final Phase DISMISS = new Phase(0, 300, Interpolator.EASE_IN); // Follows the introduction.
    private static final Phase EXPAND = new Phase(0, 800, Interpolator.ofSpline(0.6, 0, 0.2, 1));

    private static final double OUTLINE_LENGTH = 425; // Slightly more than the perimeter of the ring.
    private static final double KEY_DISTANCE = 45;
    private static final double FLASH_WIDTH = 5;
    private static final double MARK_SCALE = 2.1;
    private static final double MARK_OFFSET = -44; // Balances the title until the mark moves to the center.

    private static final String SYMBOLS = "0123456789ABCDEF";
    private static final int SYMBOL_STRIDE = 5; // Shares no factor with the number of symbols, so all of them appear.
    private static final int LETTER_STRIDE = 7;
    private static final double SYMBOL_MILLIS = 50;
    private static final double DECODING_START_MILLIS = 2000;
    private static final double FIRST_LETTER_MILLIS = 2500;
    private static final double LETTER_INTERVAL_MILLIS = 120;
    private static final double ENCODED_OPACITY = 0.45;

    private final Soundtrack soundtrack;
    private Runnable nextAction = () -> {
    };

    @FXML
    private Region emblem;
    @FXML
    private Node mark;
    @FXML
    private SVGPath ring;
    @FXML
    private SVGPath outline;
    @FXML
    private SVGPath key;
    @FXML
    private Node title;
    @FXML
    private HBox wordmark;
    @FXML
    private Node caption;
    @FXML
    private Node statusBar;

    /**
     * Creates the pane in its initial state, in which nothing but the background is visible. This already prepares the
     * sound, because the audio device may need as long as the remaining startup of the application.
     *
     * @param sounds the player for the soundtrack
     */
    public StartupPane(SoundPlayer sounds) {
        soundtrack = sounds.prepare(SoundCue.STARTUP);
        ViewLoader.loadInto(this, "/fxml/startup.fxml");
        ApplicationInfo.NAME.chars().mapToObj(Character::toString).forEach(this::addLetter);
        ring.setContent(EmblemPart.RING.outline());
        key.setContent(EmblemPart.KEY.outline());
        outline.getStrokeDashArray().setAll(OUTLINE_LENGTH);
        outline.setStrokeDashOffset(OUTLINE_LENGTH);
        mark.setScaleX(MARK_SCALE);
        mark.setScaleY(MARK_SCALE);
        mark.setTranslateY(MARK_OFFSET);
    }

    /**
     * Plays the animation as soon as the window is showing. The user can skip it with a mouse button or any key
     * except modifiers. The pane must be part of a scene.
     *
     * @param next the action that replaces this pane, which runs at once and without sound if motion is reduced
     */
    public void play(Runnable next) {
        nextAction = next;
        if (Motion.isReduced()) {
            skip();
            return;
        }

        requestFocus();
        Stream<KeyFrame> limits = Stream.of(
                new KeyFrame(Duration.ZERO, _ -> soundtrack.start()), new KeyFrame(INTRODUCTION));
        animate(join(limits, drawMark(), decodeTitle()), () -> animate(becomeLoginScreen(), nextAction));
    }

    /**
     * Replaces this pane early, which also stops its animation. Otherwise, the sound ends on the login screen.
     */
    @FXML
    private void skip() {
        soundtrack.fadeOut();
        nextAction.run();
    }

    /**
     * Skips on the key press already, so that the login screen receives the typed character if it is a digit.
     */
    @FXML
    private void skipOnKey(KeyEvent event) {
        if (!event.getCode().isModifierKey()) { // Switching to another window with Alt+Tab is not meant to skip.
            skip();
        }
    }

    private void animate(Stream<KeyFrame> frames, Runnable next) {
        var animation = new Timeline(frames.toArray(KeyFrame[]::new));
        animation.setOnFinished(_ -> next.run());
        Motion.playWhileShowing(this, animation);
    }

    private Stream<KeyFrame> drawMark() {
        return join(
                TRACE.change(outline.strokeDashOffsetProperty(), OUTLINE_LENGTH, 0),
                FILL.change(ring.opacityProperty(), 0, 1),
                INSERT_KEY.change(key.opacityProperty(), 0, 1),
                INSERT_KEY.change(key.translateXProperty(), KEY_DISTANCE, 0),
                FLASH.change(outline.strokeWidthProperty(), outline.getStrokeWidth(), FLASH_WIDTH),
                FLASH.change(outline.opacityProperty(), 1, 0));
    }

    private Stream<KeyFrame> decodeTitle() {
        List<Node> letters = wordmark.getChildren();
        Stream<KeyFrame> decoding = IntStream.range(0, letters.size()).boxed()
                .flatMap(i -> decode((Label) letters.get(i), i));
        return Stream.concat(decoding, SHOW_CAPTION.change(caption.opacityProperty(), 0, 1));
    }

    /**
     * Lets the ring grow to the size of the emblem, which depends on the window and is only known once it is showing.
     */
    private Stream<KeyFrame> becomeLoginScreen() {
        double horizontalGrowth = emblem.getWidth() / (ring.getLayoutBounds().getWidth() * MARK_SCALE);
        double verticalGrowth = emblem.getHeight() / (ring.getLayoutBounds().getHeight() * MARK_SCALE);
        return join(
                DISMISS.change(title.opacityProperty(), 1, 0),
                DISMISS.change(key.opacityProperty(), 1, 0),
                DISMISS.change(emblem.opacityProperty(), 0, 1),
                EXPAND.change(ring.opacityProperty(), 1, 0),
                EXPAND.change(statusBar.opacityProperty(), 0, 1),
                EXPAND.change(mark.scaleXProperty(), MARK_SCALE, MARK_SCALE * horizontalGrowth),
                EXPAND.change(mark.scaleYProperty(), MARK_SCALE, MARK_SCALE * verticalGrowth),
                EXPAND.change(mark.translateYProperty(), MARK_OFFSET, 0),
                EXPAND.change(emblem.scaleXProperty(), 1 / horizontalGrowth, 1),
                EXPAND.change(emblem.scaleYProperty(), 1 / verticalGrowth, 1),
                EXPAND.change(emblem.translateYProperty(), MARK_OFFSET, 0));
    }

    /**
     * Cycles through symbols until the letter is revealed. Each letter takes a little longer than the previous one.
     */
    private void addLetter(String text) {
        var letter = new Label(text);
        letter.getStyleClass().add("wordmark");
        letter.setOpacity(0);
        wordmark.getChildren().add(letter);
    }

    private static Stream<KeyFrame> decode(Label letter, int index) {
        double revealed = FIRST_LETTER_MILLIS + index * LETTER_INTERVAL_MILLIS;
        int symbolCount = (int) ((revealed - DECODING_START_MILLIS) / SYMBOL_MILLIS);
        Stream<KeyFrame> symbols = IntStream.range(0, symbolCount).mapToObj(step -> {
            int symbol = (index * LETTER_STRIDE + step * SYMBOL_STRIDE) % SYMBOLS.length();
            double time = DECODING_START_MILLIS + step * SYMBOL_MILLIS;
            return show(letter, String.valueOf(SYMBOLS.charAt(symbol)), ENCODED_OPACITY, time);
        });
        return Stream.concat(symbols, Stream.of(show(letter, letter.getText(), 1, revealed)));
    }

    private static KeyFrame show(Label letter, String text, double opacity, double millis) {
        return new KeyFrame(Duration.millis(millis),
                new KeyValue(letter.textProperty(), text, Interpolator.DISCRETE),
                new KeyValue(letter.opacityProperty(), opacity, Interpolator.DISCRETE));
    }

    @SafeVarargs
    private static Stream<KeyFrame> join(Stream<KeyFrame>... parts) {
        return Stream.of(parts).flatMap(Function.identity());
    }

    /**
     * A section of the animation.
     */
    private record Phase(double startMillis, double endMillis, Interpolator easing) {

        /**
         * Changes a property during this phase. Before, the property drifts from its current value to the first one.
         */
        Stream<KeyFrame> change(DoubleProperty property, double from, double to) {
            return Stream.of(
                    new KeyFrame(Duration.millis(startMillis), new KeyValue(property, from)),
                    new KeyFrame(Duration.millis(endMillis), new KeyValue(property, to, easing)));
        }
    }
}
