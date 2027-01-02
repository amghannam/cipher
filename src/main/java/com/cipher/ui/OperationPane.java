package com.cipher.ui;

import com.cipher.operation.FailureDescription;
import com.cipher.operation.LeftoverOutput;
import com.cipher.operation.ProgressSnapshot;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import com.cipher.ui.control.Visibility;
import java.util.ArrayList;
import java.util.Optional;
import java.util.OptionalDouble;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.VBox;

/**
 * Shows the progress of an operation and, afterward, its outcome. The pane takes no space while it has nothing to show.
 */
public final class OperationPane extends VBox {

    private static final double ENTRANCE_OFFSET = 18;
    private static final String SEPARATOR = "   \u00B7   ";

    @FXML
    private StatusLabel status;
    @FXML
    private Label percentage;
    @FXML
    private ProgressBar progressBar;
    @FXML
    private Label details;
    @FXML
    private Label leftoverWarning;
    @FXML
    private Button cancelButton;
    @FXML
    private Button openButton;
    @FXML
    private Button dismissButton;
    private ResultLocation result;

    /**
     * Creates a hidden pane.
     */
    public OperationPane() {
        ViewLoader.loadInto(this, "/fxml/operation-pane.fxml");
        Visibility.collapseWhenHidden(
                this, percentage, progressBar, leftoverWarning, cancelButton, openButton, dismissButton);
        setMinHeight(USE_PREF_SIZE); // Keeps a crowded window from squeezing out the progress bar.
        openButton.setOnAction(_ -> openResult());
        dismissButton.setOnAction(_ -> hide());
        setVisible(false);
    }

    /**
     * Sets the action of the cancel button.
     *
     * @param action the action that requests cancellation
     */
    public void setOnCancel(Runnable action) {
        cancelButton.setOnAction(_ -> {
            cancelButton.setDisable(true);
            status.show(Tone.ACTIVE, "Stopping and removing temporary files");
            action.run();
        });
    }

    /**
     * Prepares the pane for a new operation.
     */
    public void begin() {
        showRunning(true);
        cancelButton.setDisable(false);
        percentage.setText("");
        progressBar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        status.show(Tone.ACTIVE, "Starting");
        details.setText("");
        requestFocus(); // Pressing Enter twice must not start an operation and cancel it at once.
    }

    /**
     * Shows progress. Reports that arrive after a cancellation request are ignored.
     *
     * @param progress the current state
     */
    public void showProgress(ProgressSnapshot progress) {
        if (cancelButton.isDisabled()) {
            return;
        }

        OptionalDouble fraction = progress.fraction();
        status.show(Tone.ACTIVE, progress.phase().displayName());
        progressBar.setProgress(fraction.orElse(ProgressBar.INDETERMINATE_PROGRESS));
        percentage.setText(fraction.isPresent() ? DisplayFormat.percentage(fraction.getAsDouble()) : "");
        details.setText(progress.phase().isMeasurable() ? describe(progress) : "");
    }

    /**
     * Shows a successful outcome.
     *
     * @param summary     what was achieved
     * @param explanation further details
     * @param location    the result to offer for opening
     */
    public void showSuccess(String summary, String explanation, ResultLocation location) {
        showOutcome(Tone.SUCCESS, summary, explanation);
        offer(location);
    }

    /**
     * Shows a failure.
     *
     * @param failure the description of the failure
     */
    public void showFailure(FailureDescription failure) {
        var location = failure.path().map(path -> "\n" + path).orElse("");
        showOutcome(Tone.ERROR, failure.summary(), failure.advice() + location);
    }

    /**
     * Shows that the operation was cancelled.
     */
    public void showCancelled() {
        showOutcome(
                Tone.WARNING,
                "Operation cancelled",
                "The operation did not finish. Your original files are unchanged.");
    }

    /**
     * Adds a warning about temporary output to the outcome, and offers to open its folder.
     *
     * @param leftover the output that could not be deleted
     */
    public void showLeftover(LeftoverOutput leftover) {
        leftoverWarning.setText(leftover.explanation() + "\n" + leftover.path());
        leftoverWarning.setVisible(true);
        offer(new ResultLocation(leftover.path().getParent(), Optional.of(leftover.path())));
    }

    /**
     * Removes the pane from the screen.
     */
    public void hide() {
        setVisible(false);
    }

    /**
     * Explains why a folder could not be opened, unless the panel shows something else by now.
     *
     * @param location the location that was supposed to open
     * @param failure  the reason
     */
    void showOpeningFailure(ResultLocation location, FailureDescription failure) {
        if (openButton.isVisible() && location.equals(result)) {
            showFailure(failure);
        }
    }

    private void openResult() {
        var location = result;
        DesktopFolders.open(location, failure -> showOpeningFailure(location, failure));
    }

    private void offer(ResultLocation location) {
        result = location;
        openButton.setVisible(true);
    }

    private void showOutcome(Tone tone, String summary, String explanation) {
        showRunning(false);
        status.show(tone, summary);
        details.setText(explanation);
    }

    private void showRunning(boolean running) {
        if (!isVisible()) {
            setVisible(true);
            Motion.slideIn(this, 0, ENTRANCE_OFFSET);
        }

        percentage.setVisible(running);
        progressBar.setVisible(running);
        cancelButton.setVisible(running);
        dismissButton.setVisible(!running);
        openButton.setVisible(false);
        leftoverWarning.setVisible(false);
    }

    private static String describe(ProgressSnapshot progress) {
        var parts = new ArrayList<String>();
        parts.add(DisplayFormat.bytes(progress.processedBytes()) + " of " + DisplayFormat.bytes(progress.totalBytes()));
        parts.add("Elapsed " + DisplayFormat.duration(progress.elapsed()));
        progress.bytesPerSecond().ifPresent(rate -> parts.add(DisplayFormat.bytes(Math.round(rate)) + "/s"));
        progress.estimatedRemaining()
                .ifPresent(remaining -> parts.add("About " + DisplayFormat.estimate(remaining) + " left"));
        return String.join(SEPARATOR, parts);
    }
}
