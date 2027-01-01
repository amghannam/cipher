package com.cipher.ui;

import com.cipher.config.Settings;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.FailureDescription;
import com.cipher.ui.control.DirectoryField;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import java.util.List;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;

/**
 * Controls the Settings screen. Every valid change takes effect and is saved immediately.
 */
public final class SettingsController {

    private final InterfaceContext context;
    private final SoundPlayer soundPlayer;
    private boolean showing;

    @FXML
    private DirectoryField encryptionDirectory;
    @FXML
    private DirectoryField decryptionDirectory;
    @FXML
    private CheckBox startupAnimation;
    @FXML
    private CheckBox soundsEnabled;
    @FXML
    private Node soundChoices;
    @FXML
    private CheckBox completionSound;
    @FXML
    private CheckBox failureSound;
    @FXML
    private CheckBox notificationSound;
    @FXML
    private CheckBox confirmClearQueue;
    @FXML
    private CheckBox confirmClearActivity;
    @FXML
    private StatusLabel status;

    /**
     * Creates the controller.
     *
     * @param context     the shared collaborators
     * @param soundPlayer the player for sound previews
     */
    public SettingsController(InterfaceContext context, SoundPlayer soundPlayer) {
        this.context = context;
        this.soundPlayer = soundPlayer;
    }

    @FXML
    private void initialize() {
        show(context.settings().current());
        List.of(encryptionDirectory, decryptionDirectory)
                .forEach(field -> field.setFolderSelector(context.dialogs()::selectFolder));
        soundChoices.disableProperty().bind(soundsEnabled.selectedProperty().not());
        List.of(encryptionDirectory, decryptionDirectory)
                .forEach(field -> field.textProperty().addListener(_ -> save()));
        List.of(startupAnimation, soundsEnabled, completionSound, failureSound, notificationSound, confirmClearQueue,
                        confirmClearActivity)
                .forEach(box -> box.selectedProperty().addListener(_ -> save()));
        previewWhenSelected(completionSound, SoundCue.COMPLETION);
        previewWhenSelected(failureSound, SoundCue.FAILURE);
        previewWhenSelected(notificationSound, SoundCue.NOTIFICATION);
        status.show(Tone.NEUTRAL, "Changes are saved automatically");
    }

    @FXML
    private void restoreDefaults() {
        if (context.dialogs().confirm(
                "Restore the default settings?", "All preferences on this screen are reset.", "Restore defaults")) {
            show(Settings.defaults());
            save();
        }
    }

    private void show(Settings settings) {
        showing = true;
        encryptionDirectory.textProperty().set(settings.encryptionDirectory());
        decryptionDirectory.textProperty().set(settings.decryptionDirectory());
        startupAnimation.setSelected(settings.startupAnimation());
        soundsEnabled.setSelected(settings.sounds().enabled());
        completionSound.setSelected(settings.sounds().completion());
        failureSound.setSelected(settings.sounds().failure());
        notificationSound.setSelected(settings.sounds().notification());
        confirmClearQueue.setSelected(settings.confirmations().clearQueue());
        confirmClearActivity.setSelected(settings.confirmations().clearActivity());
        showing = false;
    }

    private void save() {
        if (showing) {
            return;
        }

        if (!isUsable(encryptionDirectory) || !isUsable(decryptionDirectory)) {
            status.show(Tone.WARNING, "Not saved: enter an existing folder, or leave the field empty");
            return;
        }

        try {
            context.settings().update(enteredSettings());
            status.show(Tone.SUCCESS, "Settings saved");
        } catch (FileProcessingException e) {
            status.show(Tone.ERROR, "Not saved: " + FailureDescription.of(e).summary());
        }
    }

    private Settings enteredSettings() {
        return new Settings(
                encryptionDirectory.textProperty().get().strip(),
                decryptionDirectory.textProperty().get().strip(),
                startupAnimation.isSelected(),
                new Settings.Sounds(soundsEnabled.isSelected(), completionSound.isSelected(),
                        failureSound.isSelected(), notificationSound.isSelected()),
                new Settings.Confirmations(confirmClearQueue.isSelected(), confirmClearActivity.isSelected()));
    }

    private void previewWhenSelected(CheckBox box, SoundCue cue) {
        box.setOnAction(_ -> soundPlayer.play(cue));
    }

    private static boolean isUsable(DirectoryField field) {
        return field.textProperty().get().isBlank() || field.directory().isPresent();
    }
}
