package com.cipher.application;

import com.cipher.ui.AudioDevice;
import com.cipher.ui.Dialogs;
import com.cipher.ui.InterfaceContext;
import com.cipher.ui.LoginController;
import com.cipher.ui.Motion;
import com.cipher.ui.ShellController;
import com.cipher.ui.StartupPane;
import java.nio.file.Path;
import javafx.application.ColorScheme;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.InputEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Switches the main window between the startup animation, the login screen, and the application.
 *
 * <p>Every session has its own components. Signing out discards them, so the queue, entered passphrases, and activity
 * history of one session cannot appear in the next.
 */
final class SessionNavigator {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessionNavigator.class);
    private static final String LOGIN_VIEW = "/fxml/login.fxml";
    private static final String MAIN_VIEW = "/fxml/main.fxml";
    private static final Color BACKGROUND = Color.web("#111411"); // Visible while a view fades in.
    private static final double PREFERRED_WIDTH = 1180;
    private static final double PREFERRED_HEIGHT = 800;

    private final Stage stage;
    private final Path configurationDirectory;
    private final AudioDevice audioDevice = new AudioDevice();
    private final Scene scene = new Scene(new Pane(), PREFERRED_WIDTH, PREFERRED_HEIGHT, BACKGROUND);
    private volatile CompositionRoot components; // The shutdown hook reads this field on its own thread.
    private Path requestedContainer;

    /**
     * Prepares the scene of the main window.
     *
     * @param stage                  the main window
     * @param configurationDirectory the directory for settings and sign-in attempts
     */
    SessionNavigator(Stage stage, Path configurationDirectory) {
        this.stage = stage;
        this.configurationDirectory = configurationDirectory;
        scene.getStylesheets().add(SessionNavigator.class.getResource(Dialogs.STYLE_SHEET).toExternalForm());
        scene.getPreferences().setColorScheme(ColorScheme.DARK);
        stage.setScene(scene);
    }

    /**
     * Opens a container as soon as the user has signed in.
     *
     * @param container the container
     */
    void openAfterLogin(Path container) {
        requestedContainer = container;
    }

    /**
     * Shows the startup animation, unless the user has turned it off, followed by the login screen. The login screen is
     * loaded before the animation plays, so that no delay interrupts the transition between them.
     */
    void showStartup() {
        startSession();
        if (!context().settings().current().startupAnimation()) {
            present(loadLogin());
            return;
        }

        var startup = new StartupPane(components.sounds());
        FXMLLoader login = loadLogin();
        scene.setRoot(startup);
        startup.play(() -> present(login));
    }

    /**
     * Ends the current session, if there is one, and shows the login screen.
     *
     * @return the controller of the login screen
     */
    LoginController showLogin() {
        startSession();
        return present(loadLogin());
    }

    /**
     * Returns the collaborators of the current session.
     *
     * @return the interface context
     */
    InterfaceContext context() {
        return components.context();
    }

    /**
     * Removes a copied passphrase from the clipboard, and cancels a running operation. Only the JavaFX thread may call
     * this method, because it uses the clipboard.
     */
    void endSession() {
        if (components != null) {
            components.clipboard().clear();
        }

        close();
    }

    /**
     * Cancels a running operation and waits until its temporary files are removed.
     */
    void close() {
        if (components != null) {
            components.runner().close();
        }
    }

    private void startSession() {
        endSession();
        components = new CompositionRoot(stage, configurationDirectory, audioDevice);
        components.sounds().prepareDevice();
        scene.getAccelerators().clear();
    }

    private FXMLLoader loadLogin() {
        FXMLLoader view = components.viewLoader().load(LOGIN_VIEW);
        LoginController login = view.getController();
        login.setOnAccessGranted(this::showApplication);
        login.setOnExit(Platform::exit);
        return view;
    }

    private LoginController present(FXMLLoader view) {
        LoginController login = view.getController();
        scene.setRoot(view.getRoot());
        login.focusKeypad();
        return login;
    }

    private void showApplication() {
        FXMLLoader view = components.viewLoader().load(MAIN_VIEW);
        ShellController shell = view.getController();
        shell.setOnSignOut(this::signOut);
        shell.installShortcuts(scene);
        scene.setRoot(view.getRoot());
        scene.getRoot().applyCss(); // Attaches the contents of scroll panes, which cannot receive focus before.
        Motion.fadeIn(scene.getRoot());
        LOGGER.info("Signed in");

        if (requestedContainer != null) {
            shell.openContainer(requestedContainer);
            requestedContainer = null;
        }
    }

    /**
     * Lets the application fade away before the login screen appears. It accepts no more input in the meantime.
     */
    private void signOut() {
        Parent application = scene.getRoot();
        application.addEventFilter(InputEvent.ANY, Event::consume);
        scene.getAccelerators().clear();
        Motion.fadeOut(application, () -> {
            showLogin().announceSignOut();
            LOGGER.info("Signed out");
        });
    }
}
