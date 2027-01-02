package com.cipher.ui.control;

import javafx.beans.property.StringProperty;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

/**
 * A row that names a fact and shows its value.
 */
public final class Fact extends HBox {

    private final Label name = new Label();
    private final Label value = new Label();

    /**
     * Creates a row without a name and value.
     */
    public Fact() {
        name.getStyleClass().add("fact-label");
        value.getStyleClass().add("fact-value");
        getChildren().addAll(name, value);
        getStyleClass().add("fact");
    }

    /**
     * Returns the name of the fact.
     *
     * @return the name
     */
    public String getName() {
        return name.getText();
    }

    /**
     * Sets the name of the fact.
     *
     * @param text the name
     */
    public void setName(String text) {
        name.setText(text);
    }

    /**
     * Returns the value of the fact.
     *
     * @return the value
     */
    public String getValue() {
        return value.getText();
    }

    /**
     * Sets the value of the fact.
     *
     * @param text the value
     */
    public void setValue(String text) {
        value.setText(text);
    }

    /**
     * Returns the property that holds the value.
     *
     * @return the value property
     */
    public StringProperty valueProperty() {
        return value.textProperty();
    }
}
