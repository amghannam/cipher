package com.cipher.ui;

import com.cipher.operation.ProgressSnapshot;
import com.cipher.ui.OperationCenter.ActiveOperation;
import com.cipher.ui.control.Tone;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.Pane;

/**
 * Controls the main window: navigation, the status bar, and keyboard shortcuts.
 */
public final class ShellController {

    private static final List<KeyCode> SCREEN_KEYS =
            List.of(KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3, KeyCode.DIGIT4, KeyCode.DIGIT5);
    private static final double ENTRANCE_OFFSET = 36;

    private final InterfaceContext context;
    private final ViewLoader loader;
    private final SoundPlayer sounds;
    private final Map<Screen, FXMLLoader> views = new EnumMap<>(Screen.class);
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
    private Pane content;
    @FXML
    private StatusBar statusBar;

    /**
     * Creates the controller.
     *
     * @param context the shared collaborators
     * @param loader  the loader for the screens
     * @param sounds  the player for the sign-out sound
     */
    public ShellController(InterfaceContext context, ViewLoader loader, SoundPlayer sounds) {
        this.context = context;
        this.loader = loader;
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
     * Creates a screen in advance, so that it appears without a delay. All prepared screens are visible until one of
     * them is shown, because JavaFX does not apply styles to hidden ones.
     *
     * @param screen the screen
     */
    public void prepare(Screen screen) {
        views.computeIfAbsent(screen, this::create);
    }

    /**
     * Shows a screen, which is created first if necessary.
     *
     * @param screen the screen
     */
    public void show(Screen screen) {
        prepare(screen);
        if (screen != current) {
            // Screens arrive from the side on which their navigation button is.
            boolean isForward = current == null || screen.compareTo(current) > 0;
            views.forEach((other, view) -> view.<Node>getRoot().setVisible(other == screen));
            Node root = views.get(screen).getRoot();
            root.applyCss(); // Attaches the contents of scroll panes, which cannot receive focus before.
            Motion.slideIn(root, isForward ? ENTRANCE_OFFSET : -ENTRANCE_OFFSET, 0);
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
        views.get(Screen.DECRYPT).<DecryptController>getController().open(container);
    }

    /**
     * Registers the keyboard shortcuts of the main window.
     *
     * @param scene the scene of the main window
     */
    public void installShortcuts(Scene scene) {
        for (var screen : Screen.values()) {
            var shortcut = new KeyCodeCombination(SCREEN_KEYS.get(screen.ordinal()), KeyCombination.SHORTCUT_DOWN);
            scene.getAccelerators().put(shortcut, () -> show(screen));
        }

        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F1), this::showAbout);
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.L, KeyCombination.SHORTCUT_DOWN), signOutButton::fire);
    }

    @FXML
    private void initialize() {
        buttons.putAll(Map.of(Screen.ENCRYPT, encryptButton, Screen.DECRYPT, decryptButton,
                Screen.INSPECT, inspectButton, Screen.ACTIVITY, activityButton, Screen.SETTINGS, settingsButton));
        buttons.forEach((screen, button) -> button.setOnAction(_ -> show(screen)));
        context.operations().activeProperty().subscribe(this::showStatus);
        signOutButton.disableProperty().bind(context.operations().busyProperty());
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

    private FXMLLoader create(Screen screen) {
        FXMLLoader view = loader.load(screen.view());
        content.getChildren().add(view.getRoot());
        return view;
    }

    private void showStatus(ActiveOperation active) {
        if (active == null) {
            statusBar.show(Tone.SUCCESS, "SYSTEM READY");
            return;
        }

        ProgressSnapshot progress = active.progress();
        String percentage = progress == null || progress.fraction().isEmpty()
                ? ""
                : " / " + DisplayFormat.percentage(progress.fraction().getAsDouble());
        var operation = active.task().type().displayName().toUpperCase(Locale.ROOT);
        statusBar.show(Tone.ACTIVE, operation + " IN PROGRESS" + percentage);
    }
}
