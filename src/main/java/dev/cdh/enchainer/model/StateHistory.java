package dev.cdh.enchainer.model;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Small snapshot history. Callers record the state <em>before</em> an edit.
 * Undo and redo take the current state and return the restored one.
 */
public final class StateHistory<T> {
    private final Deque<T> undoStack = new ArrayDeque<>();
    private final Deque<T> redoStack = new ArrayDeque<>();
    private final int limit;

    public StateHistory() {
        this(100);
    }

    public StateHistory(int limit) {
        this.limit = Math.max(1, limit);
    }

    public void record(T previousState) {
        undoStack.push(previousState);
        while (undoStack.size() > limit) undoStack.removeLast();
        redoStack.clear();
    }

    public T undo(T currentState) {
        if (undoStack.isEmpty()) return currentState;
        redoStack.push(currentState);
        return undoStack.pop();
    }

    public T redo(T currentState) {
        if (redoStack.isEmpty()) return currentState;
        undoStack.push(currentState);
        return redoStack.pop();
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public int undoDepth() {
        return undoStack.size();
    }

    public int redoDepth() {
        return redoStack.size();
    }

    public void clear() {
        undoStack.clear();
        redoStack.clear();
    }
}
