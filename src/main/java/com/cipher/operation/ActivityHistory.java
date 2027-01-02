package com.cipher.operation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The operations of the current session, newest first. Nothing in this history is ever written to disk.
 *
 * <p>A history is confined to one thread, which in the application is the JavaFX Application Thread.
 */
public final class ActivityHistory {

    private static final int MAXIMUM_RECORDS = 1_000;

    private final List<ActivityRecord> records = new ArrayList<>();
    private final List<Runnable> listeners = new ArrayList<>();

    /**
     * Returns the recorded operations.
     *
     * @return an immutable snapshot, newest first
     */
    public List<ActivityRecord> records() {
        return List.copyOf(records);
    }

    /**
     * Registers a callback for every change to the history.
     *
     * @param listener the callback
     */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    /**
     * Removes all finished operations. An operation that is still running remains visible.
     */
    public void clearFinished() {
        records.removeIf(entry -> entry.status().isTerminal());
        notifyListeners();
    }

    /**
     * Adds an operation, or replaces the earlier state of the same operation.
     *
     * @param entry the current state of the operation
     */
    void store(ActivityRecord entry) {
        Predicate<ActivityRecord> sameOperation = existing -> existing.id() == entry.id();
        int position = records.stream().filter(sameOperation).findFirst().map(records::indexOf).orElse(-1);

        if (position >= 0) {
            records.set(position, entry);
        } else {
            records.addFirst(entry);
        }

        if (records.size() > MAXIMUM_RECORDS) {
            records.removeLast();
        }

        notifyListeners();
    }

    private void notifyListeners() {
        listeners.forEach(Runnable::run);
    }
}
