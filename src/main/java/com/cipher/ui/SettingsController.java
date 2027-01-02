package com.cipher.ui;

import com.cipher.config.Settings;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.FailureDescription;
import com.cipher.ui.control.DirectoryField;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import java.util.List;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.util.Duration;

/**
 * Controls the Settings screen. Every valid change takes effect and is saved immediately.
 */
public final class SettingsController {

    private static final Duration MESSAGE_TIME = Duration.seconds(5);
    private static final String NEW_CONTAINERS = "new containers";
    private static final String DECRYPTED_FILES = "decrypted files";

    private final PauseTransition messageTime = new PauseTransition(MESSAGE_TIME);
    private final InterfaceContext context;
    private final SoundPlayer soundPlayer;
    private CheckedFolder encryptionFolder;
    private CheckedFolder decryptionFolder;
    private String unsavedChange = "";
    private boolean showing;

    @FXML
    private DirectoryField encryptionDirectory;
    @FXML
    private DirectoryField decryptionDirectory;
    @FXML
    private CheckBox verifyContainers;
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
        encryptionFolder = new CheckedFolder(encryptionDirectory, this::saveUnsavedChange);
        decryptionFolder = new CheckedFolder(decryptionDirectory, this::saveUnsavedChange);
        show(context.settings().current());
        List.of(encryptionDirectory, decryptionDirectory)
                .forEach(field -> field.setFolderSelector(context.dialogs()::selectFolder));
        soundChoices.disableProperty().bind(soundsEnabled.selectedProperty().not());
        saveChanges();
        previewWhenSelected(completionSound, SoundCue.COMPLETION);
        previewWhenSelected(failureSound, SoundCue.FAILURE);
        previewWhenSelected(notificationSound, SoundCue.NOTIFICATION);
        messageTime.setOnFinished(_ -> showHint());
        showHint();
    }

    @FXML
    private void restoreDefaults() {
        if (context.dialogs().confirm(
                "Restore the default settings?", "All preferences on this screen are reset.", "Restore defaults")) {
            show(Settings.defaults());
            save("default settings restored");
        }
    }

    private void show(Settings settings) {
        showing = true;
        encryptionDirectory.textProperty().set(settings.encryptionDirectory());
        decryptionDirectory.textProperty().set(settings.decryptionDirectory());
        verifyContainers.setSelected(settings.verifyContainers());
        startupAnimation.setSelected(settings.startupAnimation());
        soundsEnabled.setSelected(settings.sounds().enabled());
        completionSound.setSelected(settings.sounds().completion());
        failureSound.setSelected(settings.sounds().failure());
        notificationSound.setSelected(settings.sounds().notification());
        confirmClearQueue.setSelected(settings.confirmations().clearQueue());
        confirmClearActivity.setSelected(settings.confirmations().clearActivity());
        showing = false;
    }

    private void saveChanges() {
        saveChanges(encryptionDirectory, NEW_CONTAINERS);
        saveChanges(decryptionDirectory, DECRYPTED_FILES);
        saveChanges(verifyContainers, "verification of new containers");
        saveChanges(startupAnimation, "startup animation");
        saveChanges(soundsEnabled, "interface sounds");
        saveChanges(completionSound, "startup, completion, and sign-in sounds");
        saveChanges(failureSound, "failure sounds");
        saveChanges(notificationSound, "cancellation sound");
        saveChanges(confirmClearQueue, "confirmation before clearing the queue");
        saveChanges(confirmClearActivity, "confirmation before clearing the activity history");
    }

    private void saveChanges(DirectoryField field, String contents) {
        field.textProperty().addListener(_ -> save("folder for " + contents + " changed"));
    }

    private void saveChanges(CheckBox box, String preference) {
        box.selectedProperty().addListener(
                (_, _, selected) -> save(preference + (selected ? " turned on" : " turned off")));
    }

    private void save(String change) {
        if (!showing) {
            unsavedChange = change;
            saveUnsavedChange();
        }
    }

    /**
     * Saves as soon as both folders are checked, which can take a moment.
     */
    private void saveUnsavedChange() {
        if (unsavedChange.isEmpty() || encryptionFolder.isChecking() || decryptionFolder.isChecking()) {
            return;
        }

        var change = unsavedChange;
        unsavedChange = "";
        if (!isUsable(encryptionFolder)) {
            warnAboutFolder(NEW_CONTAINERS);
        } else if (!isUsable(decryptionFolder)) {
            warnAboutFolder(DECRYPTED_FILES);
        } else {
            update(change);
        }
    }

    private void update(String change) {
        try {
            context.settings().update(enteredSettings());
            showMessage(Tone.SUCCESS, "Saved: " + change);
            messageTime.playFromStart();
        } catch (FileProcessingException e) {
            showMessage(Tone.ERROR, "Not saved: " + FailureDescription.of(e).summary());
        }
    }

    private void warnAboutFolder(String contents) {
        showMessage(Tone.WARNING, "Not saved: enter an existing folder for " + contents + ", or leave the field empty");
    }

    /**
     * Shows the result of the latest change. Fading in distinguishes it from an equal message about an earlier change.
     */
    private void showMessage(Tone tone, String message) {
        messageTime.stop(); // Problems stay visible until they are solved.
        status.show(tone, message);
        Motion.fadeIn(status);
    }

    private void showHint() {
        status.show(Tone.NEUTRAL, "Changes are saved automatically");
    }

    private Settings enteredSettings() {
        return new Settings(
                encryptionDirectory.textProperty().get().strip(),
                decryptionDirectory.textProperty().get().strip(),
                startupAnimation.isSelected(),
                verifyContainers.isSelected(),
                new Settings.Sounds(soundsEnabled.isSelected(), completionSound.isSelected(),
                        failureSound.isSelected(), notificationSound.isSelected()),
                new Settings.Confirmations(confirmClearQueue.isSelected(), confirmClearActivity.isSelected()));
    }

    private void previewWhenSelected(CheckBox box, SoundCue cue) {
        box.setOnAction(_ -> soundPlayer.play(cue));
    }

    private static boolean isUsable(CheckedFolder folder) {
        return folder.isBlank() || folder.folder().isPresent();
    }
}
