package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.container.EntryPath;
import com.cipher.container.EntryType;
import com.cipher.container.ManifestEntry;
import java.util.List;
import javafx.event.ActionEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(FxToolkitExtension.class)
class FilterFieldTest {

    private FilterField field;
    private EntryTable<ContentEntry> table;

    @BeforeEach
    void createField() throws Exception {
        FxToolkit.run(() -> {
            field = new FilterField();
            table = new EntryTable<>();
            table.show(List.of(
                    new ContentEntry(new ManifestEntry(EntryType.FILE, EntryPath.parse("a.txt"), 0, 0)),
                    new ContentEntry(new ManifestEntry(EntryType.FILE, EntryPath.parse("b.txt"), 0, 0))));
        });
    }

    @Test
    void enterKeySelectsFirstMatch() throws Exception {
        FxToolkit.run(() -> {
            field.leadTo(table);
            field.fireEvent(new ActionEvent());
        });

        List<ContentEntry> selected = FxToolkit.call(table::selectedEntries);
        assertEquals(List.of("a.txt"), selected.stream().map(ContentEntry::name).toList());
    }

    @Test
    void typingInTableContinuesFilter() throws Exception {
        FxToolkit.run(() -> {
            field.followTypingIn(table);
            type("b", false);
            type("\r", false);
            type(" ", false);
            type("c", true);
            type(".", false);
        });

        assertEquals("b.", field.getText());
    }

    private void type(String character, boolean alt) {
        table.fireEvent(new KeyEvent(
                KeyEvent.KEY_TYPED, character, "", KeyCode.UNDEFINED, false, false, alt, false));
    }
}
