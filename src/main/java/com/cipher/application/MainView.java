package com.cipher.application;

import com.cipher.ui.Screen;
import com.cipher.ui.ShellController;
import com.cipher.ui.Theme;
import com.cipher.ui.ViewLoader;
import java.util.ArrayDeque;
import java.util.Queue;
import javafx.animation.PauseTransition;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.util.Duration;

/**
 * The view of the application, which is prepared out of sight while the login screen waits for the access code.
 *
 * <p>Creating everything at once would freeze the window for about half a second. The view is therefore created in
 * steps, all of them on the JavaFX thread, and input is handled in between. Screens that are missing when the user
 * signs in are created as soon as they are opened.
 */
final class MainView {

    private static final String RESOURCE = "/fxml/main.fxml";
    private static final Duration DELAY = Duration.millis(800); // Lets the login screen finish its entrance.
    private static final Duration PAUSE = Duration.millis(50);

    private final ViewLoader loader;
    private final Scene scene;
    private final Queue<Runnable> steps = new ArrayDeque<>();
    private final PauseTransition pause = new PauseTransition(DELAY);
    private ShellController shell;

    /**
     * Plans the preparation.
     *
     * @param loader the loader for the views of the session
     * @param width  the expected width
     * @param height the expected height
     */
    MainView(ViewLoader loader, double width, double height) {
        this.loader = loader;
        scene = new Scene(new Pane(), width, height);
        Theme.apply(scene, scene.getStylesheets());

        addStep(this::shell);
        for (var screen : Screen.values()) {
            addStep(() -> shell().prepare(screen));
        }

        pause.setOnFinished(_ -> continuePreparation());
    }

    /**
     * Starts the preparation, which continues until everything is ready or {@link #release} is called.
     */
    void prepare() {
        pause.play();
    }

    /**
     * Ends the preparation and hands over the view, so that it can be shown in a window.
     *
     * @return the root of the view
     */
    Parent release() {
        pause.stop();
        steps.clear();
        Parent root = root();
        scene.setRoot(new Pane()); // A node can only be the root of one scene.
        return root;
    }

    /**
     * Returns the controller of the view, which is created first if necessary.
     *
     * @return the controller
     */
    ShellController shell() {
        if (shell == null) {
            FXMLLoader view = loader.load(RESOURCE);
            shell = view.getController();
            scene.setRoot(view.getRoot());
        }

        return shell;
    }

    /**
     * Returns the root of the view, which is created first if necessary. It must not be called after {@link #release}.
     *
     * @return the root
     */
    Parent root() {
        shell();
        return scene.getRoot();
    }

    private void addStep(Runnable creation) {
        steps.add(creation);
        steps.add(this::layOut);
    }

    private void layOut() {
        root().applyCss();
        root().layout();
    }

    private void continuePreparation() {
        steps.remove().run();
        if (!steps.isEmpty()) {
            pause.setDuration(PAUSE);
            pause.playFromStart();
        }
    }
}
