package com.cipher.ui;

import com.cipher.access.AccessCode;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * Shows how many digits of the access code were entered, but never the digits themselves.
 */
public final class CodeDisplay extends HBox {

    private static final PseudoClass FILLED = PseudoClass.getPseudoClass("filled");
    private static final PseudoClass AWAITING = PseudoClass.getPseudoClass("awaiting");
    private static final PseudoClass CURSOR = PseudoClass.getPseudoClass("cursor");

    /**
     * Creates a display with one slot for every digit. The FXML loader calls this constructor.
     */
    public CodeDisplay() {
        getStyleClass().add("code-display");
        for (int i = 0; i < AccessCode.LENGTH; i++) {
            var slot = new Region();
            slot.getStyleClass().add("code-slot");
            setHgrow(slot, Priority.ALWAYS);
            getChildren().add(slot);
        }

        Motion.blink(this, CURSOR);
    }

    /**
     * Shows the state of the entry.
     *
     * @param entry    the entered digits
     * @param editable whether the next slot is waiting for a digit
     */
    void show(AccessCodeEntry entry, boolean editable) {
        for (int i = 0; i < AccessCode.LENGTH; i++) {
            Node slot = getChildren().get(i);
            slot.pseudoClassStateChanged(FILLED, i < entry.length());
            slot.pseudoClassStateChanged(AWAITING, editable && i == entry.length());
        }

        setAccessibleText(entry.length() + " of " + AccessCode.LENGTH + " digits entered");
    }
}
