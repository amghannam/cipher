package com.cipher.ui.control;

import javafx.scene.control.PasswordField;
import javafx.scene.control.Skin;
import javafx.scene.control.skin.TextFieldSkin;

/**
 * A password field whose text can be revealed on request.
 *
 * <p>The field stays a {@link PasswordField} while its text is visible, so copying to the clipboard remains disabled
 * and the text is never handed to a second control.
 */
final class MaskedTextField extends PasswordField {

    private boolean revealed;

    @Override
    protected Skin<?> createDefaultSkin() {
        return new MaskingSkin(this);
    }

    /**
     * Shows or masks the text.
     *
     * @param reveal whether to show the text
     */
    void setRevealed(boolean reveal) {
        revealed = reveal;
        setSkin(createDefaultSkin()); // The skin computes the displayed text only when it is created or edited.
    }

    private static final class MaskingSkin extends TextFieldSkin {

        private static final String MASK_CHARACTER = "\u2022";

        private MaskingSkin(MaskedTextField field) {
            super(field);
        }

        /**
         * Reads the state from the field because the parent constructor may already call this method. A replaced skin
         * has no field anymore but is still notified of edits until it is collected, and must not retain the text.
         */
        @Override
        protected String maskText(String text) {
            MaskedTextField field = (MaskedTextField) getSkinnable();
            if (field == null) {
                return "";
            }

            return field.revealed ? text : MASK_CHARACTER.repeat(text.length());
        }
    }
}
