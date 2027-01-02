package com.cipher.ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * The contents of the About dialog.
 */
final class AboutPane extends VBox {

    @FXML
    private Label version;
    @FXML
    private Label javaRuntime;
    @FXML
    private Label interfaceLibrary;

    /**
     * Creates the pane with the details of this build and runtime.
     */
    AboutPane() {
        ViewLoader.loadInto(this, "/fxml/about.fxml");
        version.setText("Version " + ApplicationInfo.load().version());
        javaRuntime.setText(System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
        interfaceLibrary.setText("JavaFX " + System.getProperty("javafx.version"));
    }
}
