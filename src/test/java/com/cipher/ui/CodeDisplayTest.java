package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.access.AccessCode;
import java.util.List;
import javafx.css.PseudoClass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(FxToolkitExtension.class)
class CodeDisplayTest {

    private final AccessCodeEntry entry = new AccessCodeEntry();

    @Test
    void everyDigitHasSlot() throws Exception {
        var display = FxToolkit.call(CodeDisplay::new);

        assertEquals(AccessCode.LENGTH, display.getChildren().size());
    }

    @Test
    void enteredDigitsFillSlotsAndNextOneWaits() throws Exception {
        entry.append(0);
        entry.append(4);

        CodeDisplay display = show(true);

        assertEquals(List.of(0, 1), slotsWith(display, "filled"));
        assertEquals(List.of(2), slotsWith(display, "awaiting"));
        assertEquals("2 of 4 digits entered", display.getAccessibleText());
    }

    @Test
    void noSlotWaitsWhileKeypadIsLocked() throws Exception {
        assertEquals(List.of(), slotsWith(show(false), "awaiting"));
    }

    private CodeDisplay show(boolean editable) throws Exception {
        return FxToolkit.call(() -> {
            var display = new CodeDisplay();
            display.show(entry, editable);
            return display;
        });
    }

    private static List<Integer> slotsWith(CodeDisplay display, String state) {
        return display.getChildren().stream()
                .filter(slot -> slot.getPseudoClassStates().contains(PseudoClass.getPseudoClass(state)))
                .map(display.getChildren()::indexOf)
                .toList();
    }
}
