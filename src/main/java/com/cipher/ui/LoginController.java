package com.cipher.ui;

import com.cipher.access.AccessCode;
import com.cipher.access.LoginGuard;
import com.cipher.ui.control.EmblemLight;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import java.util.regex.Pattern;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

/**
 * Controls the login screen, whose keypad accepts input from the mouse and the keyboard.
 */
public final class LoginController {

    private static final PseudoClass FILLED = PseudoClass.getPseudoClass("filled");
    private static final PseudoClass AWAITING = PseudoClass.getPseudoClass("awaiting");
    private static final PseudoClass CURSOR = PseudoClass.getPseudoClass("cursor");
    private static final Duration CONFIRMATION_TIME = Duration.millis(450);
    private static final Duration COUNTDOWN_INTERVAL = Duration.millis(250);
    private static final String CODE_HINT = " Every seasoned agent tries the same code first.";
    private static final Pattern DIGIT = Pattern.compile("[0-9]");

    private final LoginGuard guard;
    private final SoundPlayer sounds;
    private final AccessCodeEntry entry = new AccessCodeEntry();
    private final Timeline countdown = new Timeline(new KeyFrame(COUNTDOWN_INTERVAL, _ -> updateLockout()));
    private Runnable accessGrantedHandler = () -> {
    };
    private Runnable exitHandler = () -> {
    };

    @FXML
    private Parent root;
    @FXML
    private EmblemLight light;
    @FXML
    private Node content;
    @FXML
    private Node keypad;
    @FXML
    private HBox display;
    @FXML
    private StatusLabel accessStatus;
    @FXML
    private Label hint;
    @FXML
    private StatusBar statusBar;

    /**
     * Creates the controller.
     *
     * @param guard  the protection against repeated failures
     * @param sounds the player for the keypad, the access signals, and the exit button
     */
    public LoginController(LoginGuard guard, SoundPlayer sounds) {
        this.guard = guard;
        this.sounds = sounds;
    }

    /**
     * Sets the action that opens the application.
     *
     * @param handler the action to run once access is granted
     */
    public void setOnAccessGranted(Runnable handler) {
        accessGrantedHandler = handler;
    }

    /**
     * Sets the action that closes the application.
     *
     * @param handler the action to run when the user exits
     */
    public void setOnExit(Runnable handler) {
        exitHandler = handler;
    }

    /**
     * Directs keyboard input to the keypad. The view must be part of a scene.
     */
    public void focusKeypad() {
        root.requestFocus();
    }

    /**
     * Confirms that the previous session has ended, until the user enters a digit.
     */
    public void announceSignOut() {
        accessStatus.show(Tone.SUCCESS, "SESSION CLOSED");
    }

    @FXML
    private void initialize() {
        countdown.setCycleCount(Animation.INDEFINITE);
        Motion.circle(light);
        Motion.enter(content);
        Motion.blink(display, CURSOR);
        awaitCode();
        if (isLockedOut()) {
            startLockout();
        }
    }

    @FXML
    private void pressDigit(ActionEvent event) {
        enter(Integer.parseInt(((Button) event.getSource()).getText()));
    }

    @FXML
    private void typeDigit(KeyEvent event) {
        String typed = event.getCharacter();
        if (DIGIT.matcher(typed).matches()) {
            enter(Integer.parseInt(typed));
        }
    }

    @FXML
    private void pressKey(KeyEvent event) {
        switch (event.getCode()) {
            case BACK_SPACE -> removeLast();
            case DELETE, ESCAPE -> clear();
            default -> {
            } // Digits arrive as typed characters, independent of the keyboard layout.
        }
    }

    @FXML
    private void removeLast() {
        correct(entry::removeLast);
    }

    @FXML
    private void clear() {
        correct(entry::clear);
    }

    @FXML
    private void exit() {
        sounds.play(SoundCue.EXIT);
        exitHandler.run();
    }

    private void correct(Runnable correction) {
        if (isEditable()) {
            correction.run();
            showEntry();
        }
    }

    private boolean isEditable() {
        return !isSignedIn() && !isLockedOut();
    }

    /**
     * Returns whether the access code was entered. Only the correct one stays complete, because others are cleared.
     */
    private boolean isSignedIn() {
        return entry.isComplete();
    }

    private void enter(int digit) {
        if (isSignedIn()) {
            return;
        }

        if (isLockedOut()) {
            startLockout(); // Another instance may have started the lockout.
            return;
        }

        entry.append(digit);
        showEntry();
        if (!entry.isComplete()) {
            sounds.play(SoundCue.DIGIT_ENTERED);
        } else if (AccessCode.matches(entry.digits())) {
            grantAccess();
        } else {
            denyAccess();
        }
    }

    private void grantAccess() {
        guard.recordSuccess();
        disableKeypad();
        hint.setVisible(false);
        accessStatus.show(Tone.SUCCESS, "ACCESS GRANTED");
        statusBar.show(Tone.SUCCESS, "TERMINAL UNLOCKED");
        sounds.play(SoundCue.DIGIT_ENTERED, SoundCue.ACCESS_GRANTED);

        var confirmation = new PauseTransition(CONFIRMATION_TIME);
        confirmation.setOnFinished(_ -> accessGrantedHandler.run());
        confirmation.play();
    }

    private void denyAccess() {
        int attemptsLeft = guard.recordFailure();
        sounds.play(SoundCue.DIGIT_ENTERED, SoundCue.FAILURE);
        Motion.shake(display);
        discardDigits();
        if (attemptsLeft == 0) {
            startLockout();
            return;
        }

        accessStatus.show(Tone.ERROR, "ACCESS DENIED");
        var warning = DisplayFormat.count(attemptsLeft, "attempt") + " left before lockout.";
        hint.setText(attemptsLeft == 1 ? warning + CODE_HINT : warning);
        hint.setVisible(true);
    }

    private void discardDigits() {
        entry.clear();
        showDigits();
    }

    private boolean isLockedOut() {
        return guard.remainingLockout().isPositive();
    }

    private void startLockout() {
        discardDigits();
        disableKeypad();
        statusBar.show(Tone.ERROR, "LOCKOUT ACTIVE");
        hint.setText("Too many failed attempts. The countdown continues while CIPHER is closed.");
        hint.setVisible(true);
        updateLockout();
        countdown.play();
    }

    /**
     * Advances the countdown, and ends the lockout once its time is over.
     */
    private void disableKeypad() {
        focusKeypad(); // The focus would otherwise move from a key to the Exit button.
        keypad.setDisable(true);
    }

    private void updateLockout() {
        guard.limitLockout();
        if (isLockedOut()) {
            showRemainingLockout();
        } else {
            countdown.stop();
            awaitCode();
        }
    }

    private void showRemainingLockout() {
        accessStatus.show(Tone.ERROR, "LOCKED OUT / " + DisplayFormat.countdown(guard.remainingLockout()));
    }

    private void awaitCode() {
        keypad.setDisable(false);
        hint.setVisible(false);
        statusBar.show(Tone.WARNING, "TERMINAL LOCKED");
        showEntry();
    }

    private void showEntry() {
        accessStatus.show(Tone.NEUTRAL, "ENTER ACCESS CODE");
        showDigits();
    }

    private void showDigits() {
        boolean editable = isEditable();
        for (int i = 0; i < display.getChildren().size(); i++) {
            Node slot = display.getChildren().get(i);
            slot.pseudoClassStateChanged(FILLED, i < entry.length());
            slot.pseudoClassStateChanged(AWAITING, editable && i == entry.length());
        }

        display.setAccessibleText(entry.length() + " of " + display.getChildren().size() + " digits entered");
    }
}
