package com.cipher.ui;

import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

/**
 * The bar at the bottom of the window, which shows a status and the version of the application.
 */
public final class StatusBar extends HBox {

    @FXML
    private StatusLabel status;
    @FXML
    private Label version;

    /**
     * Creates a bar without a status. The FXML loader calls this constructor.
     */
    public StatusBar() {
        ViewLoader.loadInto(this, "/fxml/status-bar.fxml");
        version.setText("VERSION " + ApplicationInfo.load().version());
    }

    /**
     * Shows a status.
     *
     * @param tone the meaning of the status
     * @param text the status
     */
    void show(Tone tone, String text) {
        status.show(tone, text);
    }
}
