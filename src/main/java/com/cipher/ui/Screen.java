package com.cipher.ui;

/**
 * The primary screens, in navigation order.
 */
public enum Screen {

    /**
     * Packages files into a new container.
     */
    ENCRYPT("/fxml/encrypt.fxml"),

    /**
     * Restores the contents of a container.
     */
    DECRYPT("/fxml/decrypt.fxml"),

    /**
     * Examines a container.
     */
    INSPECT("/fxml/inspect.fxml"),

    /**
     * Lists the operations of the session.
     */
    ACTIVITY("/fxml/activity.fxml"),

    /**
     * Changes preferences.
     */
    SETTINGS("/fxml/settings.fxml");

    private final String view;

    Screen(String view) {
        this.view = view;
    }

    /**
     * Returns the view of this screen.
     *
     * @return the location of the FXML file on the class path
     */
    String view() {
        return view;
    }
}
