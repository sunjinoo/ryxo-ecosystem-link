package com.dsx.widgets;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The layout studio's undo and redo history, with the one rule that makes them honest: a step is taken only when the
 * snapshot it names can actually be put on the canvas.
 *
 * <p>Undo and redo used to pop first and restore second, so a snapshot that restore refused was consumed anyway: the
 * history shifted by one, the screen did not change, and the page still said the undo had happened. The rule is here
 * rather than in the window so it can be driven without one: {@link #undo()} and {@link #redo()} answer the snapshot to
 * restore, or null when they declined, and a decline leaves the history exactly as it was.
 *
 * <p>The snapshots are the page's own writing, so a refusal should be impossible; that is the reason a refusal must not
 * quietly eat a step, because it means something else wrote the history and the person needs to see the reason.
 */
public final class LayoutHistory {

    private final Deque<String> undo = new ArrayDeque<>();
    private final Deque<String> redo = new ArrayDeque<>();
    private static final int LIMIT = 60;

    /** Records the state before a change. A new change makes the redo path unreachable, so it is cleared. */
    public void push(String snapshot) {
        if (snapshot == null) return;
        undo.push(snapshot);
        while (undo.size() > LIMIT) undo.removeLast();
        redo.clear();
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    public int undoDepth() {
        return undo.size();
    }

    public int redoDepth() {
        return redo.size();
    }

    /** The states that can be stepped back to, most recent first, for the page's history list. */
    public java.util.List<String> undoSnapshots() {
        return new java.util.ArrayList<>(undo);
    }

    /** Why the last step was declined, for the page to say: the reading of the snapshot it would have used. */
    public String topProblem() {
        String top = undo.peek() != null ? undo.peek() : redo.peek();
        return top == null ? "the snapshot is not there" : LayoutImport.read(top).refusal;
    }

    /**
     * The snapshot to put on the canvas, or null when there is nothing to undo or the snapshot cannot be used. The
     * caller passes the state it is leaving so it can be replayed by redo. Nothing is consumed on a refusal.
     */
    public String undo(String current) {
        return take(undo, redo, current);
    }

    /** The same in the other direction. */
    public String redo(String current) {
        return take(redo, undo, current);
    }

    private static String take(Deque<String> from, Deque<String> to, String current) {
        if (from.isEmpty()) return null;
        String next = from.peek();
        if (LayoutImport.read(next).refused()) return null;      // declined: the history is left alone
        from.pop();
        if (current != null) to.push(current);
        return next;
    }
}
