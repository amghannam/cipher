package com.cipher.ui.control;

import com.cipher.FxToolkit;
import com.cipher.crypto.Passphrase;
import javafx.scene.Scene;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.text.Text;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PassphraseFieldTest {

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        FxToolkit.start();
    }

    @Test
    void textIsVisibleOnlyWhileRevealed() throws Exception {
        FxToolkit.run(() -> {
            PassphraseField field = showField();
            input(field).setText("secret");
            assertEquals("\u2022".repeat(6), displayedText(field));

            field.lookupAll(".toggle-button").forEach(node -> ((ToggleButton) node).setSelected(true));
            assertEquals("secret", displayedText(field));

            field.clear();
            input(field).setText("other");
            assertEquals("\u2022".repeat(5), displayedText(field));
        });
    }

    @Test
    void copyMatchesEnteredText() throws Exception {
        FxToolkit.run(() -> {
            PassphraseField field = showField();
            input(field).setText("secret");

            try (Passphrase entered = field.copyPassphrase(); Passphrase expected = Passphrase.copyOf("secret")) {
                assertTrue(entered.matches(expected));
            }
        });
    }

    private static PassphraseField showField() {
        PassphraseField field = new PassphraseField();
        new Scene(field);
        field.applyCss();
        field.layout();
        return field;
    }

    private static TextField input(PassphraseField field) {
        return (TextField) field.lookup(".password-field");
    }

    private static String displayedText(PassphraseField field) {
        field.applyCss();
        field.layout();
        return field.lookupAll(".text").stream()
                .map(Text.class::cast)
                .map(Text::getText)
                .filter(text -> !text.isEmpty() && !text.equals("Caps Lock is on"))
                .findFirst()
                .orElse("");
    }
}
