package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.SilentSettings;
import com.cipher.access.LoginGuard;
import com.cipher.config.LoginAttemptStore;
import com.cipher.config.LoginAttempts;
import com.cipher.config.SettingsStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import javafx.event.EventType;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(FxToolkitExtension.class)
class LoginControllerTest {

    private static final List<SoundCue> DIGIT = List.of(SoundCue.DIGIT_ENTERED);

    private final List<List<SoundCue>> played = new ArrayList<>();

    @TempDir
    private Path directory;

    @Test
    void everyDigitSoundsTheSame() throws Exception {
        type("123");

        assertEquals(List.of(DIGIT, DIGIT, DIGIT), played);
    }

    @Test
    void lastDigitAndDenialAreJoined() throws Exception {
        type("1234");

        assertEquals(List.of(DIGIT, DIGIT, DIGIT, List.of(SoundCue.DIGIT_ENTERED, SoundCue.FAILURE)), played);
    }

    @Test
    void lastDigitAndApprovalAreJoined() throws Exception {
        type("0451");

        assertEquals(List.of(DIGIT, DIGIT, DIGIT, List.of(SoundCue.DIGIT_ENTERED, SoundCue.ACCESS_GRANTED)), played);
    }

    @Test
    void denialSoundsAloneWhenDigitsAreTurnedOff() throws Exception {
        Files.writeString(directory.resolve("settings.json"), "{\"sounds\": {\"completion\": false}}");

        type("1234");

        assertEquals(List.of(List.of(SoundCue.FAILURE)), played);
    }

    @Test
    void onlyDigitsAreAcceptedAmongAllCharacters() throws Exception {
        var accepted = new StringBuilder();

        FxToolkit.run(() -> {
            Parent login = loadLogin().getRoot();
            for (int character = 0; character <= Character.MAX_VALUE; character++) {
                int soundsBefore = played.size();
                fireKey(login, KeyEvent.KEY_TYPED, Character.toString(character));
                fireKey(login, KeyEvent.KEY_PRESSED, "");
                if (played.size() > soundsBefore) {
                    accepted.appendCodePoint(character);
                }
            }
        });

        assertEquals("0123456789", accepted.toString());
    }

    @Test
    void severalCharactersAtOnceAreIgnored() throws Exception {
        FxToolkit.run(() -> fireKey(loadLogin().getRoot(), KeyEvent.KEY_TYPED, "0451"));

        assertEquals(List.of(), played);
    }

    @Test
    void otherCharactersAreSilent() throws Exception {
        type("a -");

        assertEquals(List.of(), played);
    }

    @Test
    void lockedKeypadIsSilent() throws Exception {
        long end = System.currentTimeMillis() + 60_000;
        new LoginAttemptStore(directory).save(new LoginAttempts(0, end));

        type("1");

        assertEquals(List.of(), played);
    }

    @Test
    void digitsAreSilentWhenSoundsAreTurnedOff() throws Exception {
        SilentSettings.saveTo(directory);

        type("1");

        assertEquals(List.of(), played);
    }

    @Test
    void exitButtonSoundsAndExitsAtOnce() throws Exception {
        List<List<SoundCue>> playedBeforeExit = new ArrayList<>();

        FxToolkit.run(() -> {
            FXMLLoader view = loadLogin();
            view.<LoginController>getController().setOnExit(() -> playedBeforeExit.addAll(played));
            ((Button) view.<Parent>getRoot().lookup(".quiet-button")).fire();
        });

        assertEquals(List.of(List.of(SoundCue.EXIT)), playedBeforeExit);
    }

    private void type(String characters) throws Exception {
        FxToolkit.run(() -> {
            Parent login = loadLogin().getRoot();
            characters.chars().mapToObj(Character::toString)
                    .forEach(character -> fireKey(login, KeyEvent.KEY_TYPED, character));
        });
    }

    private static void fireKey(Parent login, EventType<KeyEvent> type, String character) {
        login.fireEvent(new KeyEvent(type, character, "", KeyCode.BACK_SPACE, false, false, false, false));
    }

    private FXMLLoader loadLogin() {
        var device = new AudioDevice(() -> null, _ -> {
        });
        var sounds = new SoundPlayer(new SettingsModel(new SettingsStore(directory)), device, played::add);
        var guard = new LoginGuard(new LoginAttemptStore(directory), Clock.systemUTC());
        FXMLLoader view = new ViewLoader(_ -> new LoginController(guard, sounds)).load("/fxml/login.fxml");
        new Scene(view.<Parent>getRoot());
        return view;
    }
}
