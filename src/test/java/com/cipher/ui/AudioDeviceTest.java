package com.cipher.ui;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;

class AudioDeviceTest {

    private final List<String> calls = new ArrayList<>();

    @Test
    void lineStaysOpenButStopped() {
        var device = new AudioDevice(this::recordingLine, Runnable::run);

        device.keepReady();
        device.keepReady();

        assertEquals(List.of("open", "start", "write", "drain", "stop"), calls);
    }

    @Test
    void unavailableOutputIsRequestedAgain() {
        var device = new AudioDevice(() -> {
            calls.add("request");
            throw new LineUnavailableException();
        }, Runnable::run);

        device.keepReady();
        device.keepReady();

        assertEquals(List.of("request", "request"), calls);
    }

    private SourceDataLine recordingLine() {
        return (SourceDataLine) Proxy.newProxyInstance(
                AudioDeviceTest.class.getClassLoader(), new Class<?>[]{SourceDataLine.class},
                (_, method, arguments) -> {
                    calls.add(method.getName());
                    return method.getName().equals("write") ? arguments[2] : null;
                });
    }
}
