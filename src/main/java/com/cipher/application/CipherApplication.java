package com.cipher.application;

import com.cipher.config.ApplicationDirectories;
import com.cipher.operation.FailureTrace;
import com.cipher.service.PathText;
import com.cipher.ui.ApplicationInfo;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The JavaFX application: creates the main window and shuts down safely.
 */
public final class CipherApplication extends Application {

    private static final Logger LOGGER = LoggerFactory.getLogger(CipherApplication.class);
    private static final double MINIMUM_WIDTH = 1040;
    private static final double MINIMUM_HEIGHT = 700;
    private static final List<String> FONTS = List.of(
            "ChakraPetch-SemiBold.ttf", "IBMPlexSans-Regular.ttf", "IBMPlexSans-SemiBold.ttf",
            "IBMPlexMono-Regular.ttf", "IBMPlexMono-Medium.ttf");
    private static final int[] ICON_SIZES = {16, 32, 48, 64, 128, 256};
    private static final double DEFAULT_FONT_SIZE = 13;

    private SessionNavigator navigator;

    /**
     * Creates the application. The JavaFX runtime calls this constructor.
     */
    public CipherApplication() {
        // Startup happens in start(Stage), once the JavaFX runtime is ready.
    }

    @Override
    public void start(Stage stage) {
        Thread.setDefaultUncaughtExceptionHandler(
                (_, failure) -> LOGGER.error("An unexpected error occurred: {}", FailureTrace.of(failure)));
        FONTS.forEach(CipherApplication::loadFont);
        navigator = new SessionNavigator(stage, ApplicationDirectories.forCurrentUser().configuration());
        Runtime.getRuntime().addShutdownHook(new Thread(navigator::close, "cipher-shutdown"));

        containerArgument().ifPresent(navigator::openAfterLogin);
        navigator.showStartup();
        showWindow(stage);
        LOGGER.info("Application started");
    }

    /**
     * Ends the session, which cancels a running operation and waits until its temporary files are removed.
     */
    @Override
    public void stop() {
        // JavaFX also calls this method when start(Stage) fails.
        if (navigator != null) {
            navigator.endSession();
        }

        LOGGER.info("Application stopped");
    }

    private void showWindow(Stage stage) {
        for (int size : ICON_SIZES) {
            stage.getIcons().add(new Image("/icons/cipher-" + size + ".png"));
        }

        stage.setTitle(ApplicationInfo.NAME);
        stage.setMinWidth(MINIMUM_WIDTH);
        stage.setMinHeight(MINIMUM_HEIGHT);
        stage.setOnCloseRequest(this::confirmClose);
        stage.show();
    }

    private void confirmClose(WindowEvent event) {
        var context = navigator.context();
        if (!context.operations().isBusy()) {
            return;
        }

        event.consume();
        if (context.dialogs().confirm(
                "Stop the running operation and exit?",
                "Incomplete output is removed. Your original files are not affected.",
                "Stop and exit")) {
            Platform.exit();
        }
    }

    private Optional<Path> containerArgument() {
        return getParameters().getUnnamed().stream()
                .map(CipherApplication::parsePath)
                .flatMap(Optional::stream)
                .findFirst();
    }

    private static Optional<Path> parsePath(String argument) {
        Optional<Path> path = PathText.parse(argument).map(Path::toAbsolutePath);
        if (path.isEmpty()) {
            LOGGER.warn("The command line argument is not a valid path");
        }

        return path;
    }

    private static void loadFont(String filename) {
        try (var font = CipherApplication.class.getResourceAsStream("/fonts/" + filename)) {
            if (Font.loadFont(font, DEFAULT_FONT_SIZE) == null) {
                LOGGER.warn("The font {} could not be loaded, using a system font", filename);
            }
        } catch (IOException e) {
            LOGGER.warn("The font {} could not be closed ({})", filename, e.getClass().getSimpleName());
        }
    }
}
