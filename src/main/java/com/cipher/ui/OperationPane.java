package com.cipher.ui;

import com.cipher.operation.FailureDescription;
import com.cipher.operation.OperationPhase;
import com.cipher.operation.ProgressSnapshot;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.VBox;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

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
    private Button cancelButton;
    @FXML
    private Button openButton;
    @FXML
    private Button dismissButton;
    private Path resultDirectory;

    /**
     * Creates a hidden pane.
     */
    public OperationPane() {
        ViewLoader.loadInto(this, "/fxml/operation-pane.fxml");
        managedProperty().bind(visibleProperty());
        setMinHeight(USE_PREF_SIZE); // Keeps a crowded window from squeezing out the progress bar.
        List.of(percentage, progressBar, cancelButton, openButton, dismissButton)
                .forEach(node -> node.managedProperty().bind(node.visibleProperty()));
        openButton.setOnAction(_ -> DesktopFolders.open(resultDirectory, this::showFailure));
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
        cancelButton.requestFocus();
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
        percentage.setText(fraction.isPresent() ? (int) (fraction.getAsDouble() * 100) + "%" : "");
        details.setText(progress.phase() == OperationPhase.PROCESSING ? describe(progress) : "");
    }

    /**
     * Shows a successful outcome.
     *
     * @param summary     what was achieved
     * @param explanation further details
     * @param directory   the directory to offer for opening
     */
    public void showSuccess(String summary, String explanation, Path directory) {
        showOutcome(Tone.SUCCESS, summary, explanation);
        resultDirectory = directory;
        openButton.setVisible(true);
    }

    /**
     * Shows a failure.
     *
     * @param failure the description of the failure
     */
    public void showFailure(FailureDescription failure) {
        String location = failure.path().map(path -> "\n" + path).orElse("");
        showOutcome(Tone.ERROR, failure.summary(), failure.advice() + location);
    }

    /**
     * Shows that the operation was cancelled.
     */
    public void showCancelled() {
        showOutcome(Tone.WARNING, "Operation cancelled", "No output was created. Your original files are unchanged.");
    }

    /**
     * Removes the pane from the screen.
     */
    public void hide() {
        setVisible(false);
    }

    private void showOutcome(Tone tone, String summary, String explanation) {
        showRunning(false);
        openButton.setVisible(false);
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
    }

    private static String describe(ProgressSnapshot progress) {
        List<String> parts = new ArrayList<>();
        parts.add(DisplayFormat.bytes(progress.processedBytes()) + " of " + DisplayFormat.bytes(progress.totalBytes()));
        parts.add("Elapsed " + DisplayFormat.duration(progress.elapsed()));
        progress.bytesPerSecond().ifPresent(rate -> parts.add(DisplayFormat.bytes(Math.round(rate)) + "/s"));
        progress.estimatedRemaining()
                .ifPresent(remaining -> parts.add("About " + DisplayFormat.estimate(remaining) + " left"));
        return String.join(SEPARATOR, parts);
    }
}
