package com.cipher.ui;

import com.cipher.access.AccessCode;
import com.cipher.access.LoginGuard;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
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
    private static final int DECIMAL = 10;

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
    private Node emblem;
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
    private StatusLabel terminalStatus;
    @FXML
    private Label version;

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
        version.setText("VERSION " + ApplicationInfo.load().version());
        countdown.setCycleCount(Animation.INDEFINITE);
        Motion.breathe(emblem);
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
        String character = event.getCharacter();
        int digit = character.isEmpty() ? -1 : Character.digit(character.charAt(0), DECIMAL);
        if (digit >= 0) {
            enter(digit);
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
        if (isEditable()) {
            entry.removeLast();
            showInstruction();
            showDigits();
        }
    }

    @FXML
    private void clear() {
        if (isEditable()) {
            entry.clear();
            showInstruction();
            showDigits();
        }
    }

    @FXML
    private void exit() {
        sounds.play(SoundCue.EXIT);
        exitHandler.run();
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
        showInstruction();
        showDigits();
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
        keypad.setDisable(true);
        hint.setVisible(false);
        accessStatus.show(Tone.SUCCESS, "ACCESS GRANTED");
        terminalStatus.show(Tone.SUCCESS, "TERMINAL UNLOCKED");
        sounds.play(SoundCue.DIGIT_ENTERED, SoundCue.ACCESS_GRANTED);

        var confirmation = new PauseTransition(CONFIRMATION_TIME);
        confirmation.setOnFinished(_ -> accessGrantedHandler.run());
        confirmation.play();
    }

    private void denyAccess() {
        int attemptsLeft = guard.recordFailure();
        sounds.play(SoundCue.DIGIT_ENTERED, SoundCue.FAILURE);
        Motion.shake(display);
        entry.clear();
        showDigits();
        if (attemptsLeft == 0) {
            startLockout();
            return;
        }

        accessStatus.show(Tone.ERROR, "ACCESS DENIED");
        var warning = DisplayFormat.count(attemptsLeft, "attempt") + " left before lockout.";
        hint.setText(attemptsLeft == 1 ? warning + CODE_HINT : warning);
        hint.setVisible(true);
    }

    private boolean isLockedOut() {
        return guard.remainingLockout().isPositive();
    }

    private void startLockout() {
        entry.clear();
        showDigits();
        keypad.setDisable(true);
        terminalStatus.show(Tone.ERROR, "LOCKOUT ACTIVE");
        hint.setText("Too many failed attempts. The countdown continues while CIPHER is closed.");
        hint.setVisible(true);
        updateLockout();
        countdown.play();
    }

    /**
     * Advances the countdown, and ends the lockout once its time is over.
     */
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
        terminalStatus.show(Tone.WARNING, "TERMINAL LOCKED");
        showInstruction();
        showDigits();
    }

    private void showInstruction() {
        accessStatus.show(Tone.NEUTRAL, "ENTER ACCESS CODE");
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
