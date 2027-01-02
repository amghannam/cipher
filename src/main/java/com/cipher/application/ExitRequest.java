package com.cipher.application;

import com.cipher.ui.InterfaceContext;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.stage.WindowEvent;

/**
 * Decides what happens when the user closes the window.
 *
 * <p>The window stays open until a running operation has stopped and cleaned up. Otherwise, nobody would learn about
 * temporary files that could not be deleted.
 */
final class ExitRequest {

    private final Supplier<InterfaceContext> context;
    private boolean stopping;

    /**
     * Creates the decision for a window.
     *
     * @param context the source of the collaborators of the current session
     */
    ExitRequest(Supplier<InterfaceContext> context) {
        this.context = context;
    }

    /**
     * Lets the window close if no operation is running, or if the user repeats the request while one is stopping.
     *
     * @param event the request to close the window
     */
    void handle(WindowEvent event) {
        var session = context.get();
        if (stopping || !session.operations().isBusy()) {
            return;
        }

        event.consume();
        if (session.dialogs().confirm(
                "Stop the running operation and exit?",
                "Incomplete output is removed. Your original files are not affected.",
                "Stop and exit")) {
            stopAndExit(session);
        }
    }

    private void stopAndExit(InterfaceContext session) {
        stopping = true;
        session.operations().stop(leftover -> {
            leftover.ifPresent(session.dialogs()::showLeftover);
            Platform.exit();
        });
    }
}
