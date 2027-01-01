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
    private Label runtime;

    /**
     * Creates the pane with the details of this build and runtime.
     */
    AboutPane() {
        ViewLoader.loadInto(this, "/fxml/about.fxml");
        version.setText("Version " + ApplicationInfo.load().version());
        runtime.setText("Java " + Runtime.version() + "\n"
                + System.getProperty("java.vendor") + "\n"
                + "JavaFX " + System.getProperty("javafx.runtime.version"));
    }
}
