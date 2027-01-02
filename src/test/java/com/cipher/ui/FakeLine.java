package com.cipher.ui;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import javax.sound.sampled.SourceDataLine;

/**
 * Creates audio lines that tests control.
 */
final class FakeLine {

    private FakeLine() {
        // Prevents instantiation because the handler holds the state of a line.
    }

    static SourceDataLine handledBy(InvocationHandler handler) {
        return (SourceDataLine) Proxy.newProxyInstance(
                FakeLine.class.getClassLoader(), new Class<?>[]{SourceDataLine.class}, handler);
    }
}
