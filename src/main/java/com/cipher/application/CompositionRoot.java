package com.cipher.application;

import com.cipher.access.LoginGuard;
import com.cipher.config.LoginAttemptStore;
import com.cipher.config.SettingsStore;
import com.cipher.container.ContainerEngine;
import com.cipher.crypto.KeyDerivationPolicy;
import com.cipher.crypto.PassphraseGenerator;
import com.cipher.operation.ActivityHistory;
import com.cipher.operation.OperationRunner;
import com.cipher.service.DecryptionService;
import com.cipher.service.EncryptionService;
import com.cipher.service.InspectionService;
import com.cipher.service.SourceScanner;
import com.cipher.ui.ActivityController;
import com.cipher.ui.AudioDevice;
import com.cipher.ui.ContainerSelectionController;
import com.cipher.ui.DecryptController;
import com.cipher.ui.Dialogs;
import com.cipher.ui.EncryptController;
import com.cipher.ui.EncryptionQueueController;
import com.cipher.ui.InspectController;
import com.cipher.ui.InterfaceContext;
import com.cipher.ui.LoginController;
import com.cipher.ui.NewPassphraseController;
import com.cipher.ui.OperationCenter;
import com.cipher.ui.PassphraseClipboard;
import com.cipher.ui.SettingsController;
import com.cipher.ui.SettingsModel;
import com.cipher.ui.ShellController;
import com.cipher.ui.SoundCue;
import com.cipher.ui.SoundPlayer;
import com.cipher.ui.ViewLoader;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Map;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.stage.Stage;

/**
 * Creates the components of one session and supplies controllers with their dependencies.
 */
final class CompositionRoot {

    private final ActivityHistory history = new ActivityHistory();
    private final Clock clock = Clock.systemUTC();
    private final OperationRunner runner = new OperationRunner(Platform::runLater, history, clock);
    private final SourceScanner scanner = new SourceScanner();
    private final ContainerEngine engine = new ContainerEngine(KeyDerivationPolicy.standard());
    private final InspectionService inspectionService = new InspectionService(engine);
    private final PassphraseClipboard clipboard = new PassphraseClipboard();
    private final SoundPlayer sounds;
    private final InterfaceContext context;
    private final Map<Class<?>, Supplier<Object>> controllers;

    /**
     * Connects the components.
     *
     * @param stage                  the main window
     * @param configurationDirectory the directory for settings and sign-in attempts
     * @param audioDevice            the audio output, which outlasts the session
     */
    CompositionRoot(Stage stage, Path configurationDirectory, AudioDevice audioDevice) {
        var settings = new SettingsModel(new SettingsStore(configurationDirectory));
        var loginGuard = new LoginGuard(new LoginAttemptStore(configurationDirectory), clock);
        sounds = new SoundPlayer(settings, audioDevice);
        var operations = new OperationCenter(runner, outcome -> sounds.play(SoundCue.forOutcome(outcome)));
        context = new InterfaceContext(operations, settings, new Dialogs(stage));
        controllers = Map.of(
                LoginController.class, () -> new LoginController(loginGuard, sounds),
                ShellController.class, () -> new ShellController(context, sounds),
                EncryptController.class,
                () -> new EncryptController(context, new EncryptionService(engine, scanner)),
                EncryptionQueueController.class, () -> new EncryptionQueueController(context, scanner),
                NewPassphraseController.class,
                () -> new NewPassphraseController(new PassphraseGenerator(), clipboard),
                DecryptController.class, () -> new DecryptController(context, new DecryptionService(engine)),
                ContainerSelectionController.class,
                () -> new ContainerSelectionController(context, inspectionService),
                InspectController.class, () -> new InspectController(context, inspectionService),
                ActivityController.class, () -> new ActivityController(context, history),
                SettingsController.class, () -> new SettingsController(context, sounds));
    }

    /**
     * Returns the collaborators that the screens share.
     *
     * @return the interface context
     */
    InterfaceContext context() {
        return context;
    }

    /**
     * Returns the operation runner, whose life cycle belongs to the application.
     *
     * @return the runner
     */
    OperationRunner runner() {
        return runner;
    }

    /**
     * Returns the clipboard for generated passphrases, which the end of the session clears.
     *
     * @return the clipboard
     */
    PassphraseClipboard clipboard() {
        return clipboard;
    }

    /**
     * Returns the player for interface sounds.
     *
     * @return the sound player
     */
    SoundPlayer sounds() {
        return sounds;
    }

    /**
     * Creates a loader for the views of the application.
     *
     * @return the view loader
     */
    ViewLoader viewLoader() {
        return new ViewLoader(type -> controllers.get(type).get());
    }
}
