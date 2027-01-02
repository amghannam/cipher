package com.cipher.ui;

import java.util.Optional;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.VBox;

/**
 * The buttons that start an operation and reset its input, with a hint about what is still missing.
 */
public final class OperationActions extends VBox {

    private String readyHint = "";

    @FXML
    private Button startButton;
    @FXML
    private Button resetButton;
    @FXML
    private Tooltip resetTooltip;
    @FXML
    private Label hint;

    /**
     * Creates the buttons. The FXML loader calls this constructor.
     */
    public OperationActions() {
        ViewLoader.loadInto(this, "/fxml/operation-actions.fxml");
    }

    /**
     * Returns the label of the button that starts the operation.
     *
     * @return the label
     */
    public String getStartText() {
        return startButton.getText();
    }

    /**
     * Sets the label of the button that starts the operation.
     *
     * @param text the label
     */
    public void setStartText(String text) {
        startButton.setText(text);
    }

    /**
     * Returns the action that starts the operation.
     *
     * @return the action
     */
    public EventHandler<ActionEvent> getOnStart() {
        return startButton.getOnAction();
    }

    /**
     * Sets the action that starts the operation.
     *
     * @param action the action
     */
    public void setOnStart(EventHandler<ActionEvent> action) {
        startButton.setOnAction(action);
    }

    /**
     * Returns the action that resets the input.
     *
     * @return the action
     */
    public EventHandler<ActionEvent> getOnReset() {
        return resetButton.getOnAction();
    }

    /**
     * Sets the action that resets the input.
     *
     * @param action the action
     */
    public void setOnReset(EventHandler<ActionEvent> action) {
        resetButton.setOnAction(action);
    }

    /**
     * Returns the explanation of what resetting does.
     *
     * @return the explanation
     */
    public String getResetHelp() {
        return resetTooltip.getText();
    }

    /**
     * Sets the explanation of what resetting does.
     *
     * @param text the explanation
     */
    public void setResetHelp(String text) {
        resetTooltip.setText(text);
    }

    /**
     * Returns the hint shown when the operation can start.
     *
     * @return the hint
     */
    public String getReadyHint() {
        return readyHint;
    }

    /**
     * Sets the hint shown when the operation can start.
     *
     * @param text the hint
     */
    public void setReadyHint(String text) {
        readyHint = text;
    }

    /**
     * Starts the operation as if the user had pressed the button. Nothing happens while something blocks it.
     */
    void start() {
        startButton.fire();
    }

    /**
     * Enables or disables the start of the operation. The focus waits here while the button is disabled. It would
     * otherwise move on to the button for resetting, which the next press of Enter would trigger.
     *
     * @param blocker the reason why it cannot start yet, or an empty value if it can
     */
    void showBlocker(Optional<String> blocker) {
        if (startButton.isFocused()) {
            requestFocus();
        }

        startButton.setDisable(blocker.isPresent());
        if (isFocused() && blocker.isEmpty()) {
            startButton.requestFocus();
        }

        hint.setText(blocker.orElse(readyHint));
    }
}
