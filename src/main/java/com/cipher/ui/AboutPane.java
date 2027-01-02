package com.cipher.ui;

import com.cipher.ui.control.Fact;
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
    private Fact javaRuntime;
    @FXML
    private Fact interfaceLibrary;

    /**
     * Creates the pane with the details of this build and runtime.
     */
    AboutPane() {
        ViewLoader.loadInto(this, "/fxml/about.fxml");
        version.setText("Version " + ApplicationInfo.load().version());
        javaRuntime.setValue(System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
        interfaceLibrary.setValue("JavaFX " + System.getProperty("javafx.version"));
    }
}
