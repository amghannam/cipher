package com.cipher.ui.control;

import javafx.scene.Node;

/**
 * Controls how hidden nodes affect the layout.
 */
public final class Visibility {

    private Visibility() {
        // Prevents instantiation because the nodes themselves hold the state.
    }

    /**
     * Lets nodes take no space while they are invisible.
     *
     * @param nodes the nodes
     */
    public static void collapseWhenHidden(Node... nodes) {
        for (Node node : nodes) {
            node.managedProperty().bind(node.visibleProperty());
        }
    }
}
