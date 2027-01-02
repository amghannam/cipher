package com.cipher.ui.control;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.crypto.Passphrase;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FxToolkitExtension.class)
class PassphraseFieldTest {

    @Test
    void textIsVisibleOnlyWhileRevealed() throws Exception {
        FxToolkit.run(() -> {
            var field = showField("secret");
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
            var field = showField("secret");

            try (var entered = field.copyPassphrase(); var expected = Passphrase.copyOf("secret")) {
                assertTrue(entered.matches(expected));
            }
        });
    }

    private static PassphraseField showField(String text) {
        PassphraseField field = FxToolkit.layOut(new PassphraseField());
        input(field).setText(text);
        return field;
    }

    private static TextField input(PassphraseField field) {
        return (TextField) field.lookup(".password-field");
    }

    private static String displayedText(PassphraseField field) {
        return FxToolkit.layOut(field).lookupAll(".text").stream()
                .map(Text.class::cast)
                .map(Text::getText)
                .filter(text -> !text.isEmpty() && !text.equals("Caps Lock is on"))
                .findFirst()
                .orElse("");
    }
}
