package com.cipher.ui;

import com.cipher.operation.ProgressSnapshot;
import com.cipher.ui.OperationCenter.ActiveOperation;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Controls the main window: navigation, the status bar, and keyboard shortcuts.
 */
public final class ShellController {

    private static final List<KeyCode> SCREEN_KEYS =
            List.of(KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3, KeyCode.DIGIT4, KeyCode.DIGIT5);
    private static final double ENTRANCE_OFFSET = 36;

    private final InterfaceContext context;
    private final SoundPlayer sounds;
    private final Map<Screen, Node> views = new EnumMap<>(Screen.class);
    private final Map<Screen, ToggleButton> buttons = new EnumMap<>(Screen.class);
    private Screen current;
    private Runnable signOutHandler = () -> {
    };

    @FXML
    private ToggleButton encryptButton;
    @FXML
    private ToggleButton decryptButton;
    @FXML
    private ToggleButton inspectButton;
    @FXML
    private ToggleButton activityButton;
    @FXML
    private ToggleButton settingsButton;
    @FXML
    private Button signOutButton;
    @FXML
    private Node encryptView;
    @FXML
    private Node decryptView;
    @FXML
    private Node inspectView;
    @FXML
    private Node activityView;
    @FXML
    private Node settingsView;
    @FXML
    private DecryptController decryptViewController;
    @FXML
    private StatusLabel systemStatus;
    @FXML
    private Label version;

    /**
     * Creates the controller.
     *
     * @param context the shared collaborators
     * @param sounds  the player for the sign-out sound
     */
    public ShellController(InterfaceContext context, SoundPlayer sounds) {
        this.context = context;
        this.sounds = sounds;
    }

    /**
     * Sets the action that ends the session.
     *
     * @param handler the action to run when the user signs out
     */
    public void setOnSignOut(Runnable handler) {
        signOutHandler = handler;
    }

    /**
     * Shows a screen.
     *
     * @param screen the screen
     */
    public void show(Screen screen) {
        if (screen != current) {
            // Screens arrive from the side on which their navigation button is.
            boolean isForward = current == null || screen.compareTo(current) > 0;
            views.values().forEach(view -> view.setVisible(view == views.get(screen)));
            Motion.slideIn(views.get(screen), isForward ? ENTRANCE_OFFSET : -ENTRANCE_OFFSET, 0);
            current = screen;
        }

        buttons.get(screen).setSelected(true);
    }

    /**
     * Opens a container on the Decrypt screen.
     *
     * @param container the container
     */
    public void openContainer(Path container) {
        show(Screen.DECRYPT);
        decryptViewController.open(container);
    }

    /**
     * Registers the keyboard shortcuts of the main window.
     *
     * @param scene the scene of the main window
     */
    public void installShortcuts(Scene scene) {
        for (Screen screen : Screen.values()) {
            KeyCombination shortcut =
                    new KeyCodeCombination(SCREEN_KEYS.get(screen.ordinal()), KeyCombination.SHORTCUT_DOWN);
            scene.getAccelerators().put(shortcut, () -> show(screen));
        }

        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F1), this::showAbout);
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.L, KeyCombination.SHORTCUT_DOWN), signOutButton::fire);
    }

    @FXML
    private void initialize() {
        views.putAll(Map.of(Screen.ENCRYPT, encryptView, Screen.DECRYPT, decryptView, Screen.INSPECT, inspectView,
                Screen.ACTIVITY, activityView, Screen.SETTINGS, settingsView));
        buttons.putAll(Map.of(Screen.ENCRYPT, encryptButton, Screen.DECRYPT, decryptButton,
                Screen.INSPECT, inspectButton, Screen.ACTIVITY, activityButton, Screen.SETTINGS, settingsButton));
        buttons.forEach((screen, button) -> button.setOnAction(_ -> show(screen)));
        version.setText("VERSION " + ApplicationInfo.load().version());
        context.operations().activeProperty().subscribe(this::showStatus);
        signOutButton.disableProperty().bind(context.operations().activeProperty().isNotNull());
        show(Screen.ENCRYPT);
    }

    @FXML
    private void showAbout() {
        context.dialogs().showAbout();
    }

    @FXML
    private void signOut() {
        sounds.play(SoundCue.SIGNED_OUT);
        signOutHandler.run();
    }

    private void showStatus(ActiveOperation active) {
        if (active == null) {
            systemStatus.show(Tone.SUCCESS, "SYSTEM READY");
            return;
        }

        ProgressSnapshot progress = active.progress();
        String percentage = progress == null || progress.fraction().isEmpty()
                ? ""
                : " / " + (int) (progress.fraction().getAsDouble() * 100) + "%";
        String operation = active.task().type().displayName().toUpperCase(Locale.ROOT);
        systemStatus.show(Tone.ACTIVE, operation + " IN PROGRESS" + percentage);
    }
}
