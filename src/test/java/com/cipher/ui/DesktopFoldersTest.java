package com.cipher.ui;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;


import static org.junit.jupiter.api.Assertions.assertEquals;

class DesktopFoldersTest {

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void explorerReceivesQuotedPathSeparately() {
        var item = Path.of("C:\\My files, 2027\\a,b.cph");

        List<String> command = DesktopFolders.explorerCommand(Path.of("C:\\Windows"), item);

        assertEquals(
                List.of("C:\\Windows\\explorer.exe", "/select,", "\"C:\\My files, 2027\\a,b.cph\""), command);
    }
}
