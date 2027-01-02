package com.cipher.ui;

import java.util.List;
import javafx.beans.property.ReadOnlyBooleanProperty;

/**
 * The content of a dialog in which the user selects items from a list.
 *
 * @param <T> the type of the selected items
 */
interface SelectionPane<T> {

    /**
     * Returns whether the current selection can be confirmed.
     *
     * @return the property
     */
    ReadOnlyBooleanProperty readyProperty();

    /**
     * Returns the selected items.
     *
     * @return the items, or an empty list if the selection cannot be confirmed
     */
    List<T> selection();

    /**
     * Sets the action for a double-click on a selectable item.
     *
     * @param handler the action
     */
    void setOnConfirmed(Runnable handler);

    /**
     * Moves the keyboard focus to the list.
     */
    void focusContents();
}
