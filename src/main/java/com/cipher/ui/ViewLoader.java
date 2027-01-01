package com.cipher.ui;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.util.Callback;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Loads FXML views and supplies their controllers with constructor-injected dependencies.
 */
public final class ViewLoader {

    private final Callback<Class<?>, Object> controllerFactory;

    /**
     * Creates a loader.
     *
     * @param controllerFactory the factory that creates a controller for its class
     */
    public ViewLoader(Callback<Class<?>, Object> controllerFactory) {
        this.controllerFactory = controllerFactory;
    }

    /**
     * Loads a view together with its controller.
     *
     * @param resource the location of the FXML file on the class path
     * @return the loader, which provides the root of the view and its controller
     * @throws UncheckedIOException if the view is missing or malformed
     */
    public FXMLLoader load(String resource) {
        FXMLLoader loader = new FXMLLoader(ViewLoader.class.getResource(resource));
        loader.setControllerFactory(controllerFactory);
        load(loader);
        return loader;
    }

    /**
     * Loads the contents of a custom control that acts as its own root and controller.
     *
     * @param control  the control
     * @param resource the location of the FXML file on the class path
     * @throws UncheckedIOException if the view is missing or malformed
     */
    static void loadInto(Parent control, String resource) {
        FXMLLoader loader = new FXMLLoader(ViewLoader.class.getResource(resource));
        loader.setRoot(control);
        loader.setController(control);
        load(loader);
    }

    private static void load(FXMLLoader loader) {
        try {
            loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("A view could not be loaded", e);
        }
    }
}
