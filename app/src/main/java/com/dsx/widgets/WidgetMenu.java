package com.dsx.widgets;

/**
 * The right-click rules of a desktop widget, kept away from the window so they can be checked without one.
 *
 * Every action answers in words, the same way the Widget Studio does, and a state only changes when the thing it
 * claims to do actually happened: pass-through is not recorded as on when the platform refused to set it.
 */
public final class WidgetMenu {

    private WidgetMenu() { }

    /** Pin keeps the widget above other windows; unpinning lets it fall behind them. */
    public static String setPinned(Widget w, boolean pinned) {
        if (w == null) return "Nothing changed: no widget was chosen.";
        w.pinned = pinned;
        return (pinned ? "Pinned " : "Unpinned ") + w.kind.label + ".";
    }

    /**
     * Pass-through makes the window ignore the mouse. {@code applied} is what the platform actually managed, so a
     * refusal leaves the widget taking the mouse and says why.
     */
    public static String setPassThrough(Widget w, boolean through, boolean applied, String why) {
        if (w == null) return "Nothing changed: no widget was chosen.";
        if (through && !applied) {
            w.passThrough = false;
            return w.kind.label + " still takes the mouse: " + (why == null || why.isBlank()
                    ? "this machine did not accept the change." : why);
        }
        w.passThrough = through;
        return through ? w.kind.label + " now passes clicks through to what is underneath it."
                : w.kind.label + " takes the mouse again.";
    }

    /** Close hides the widget and keeps it in the studio, so it can be brought back without losing its place. */
    public static String close(Widget w) {
        if (w == null) return "Nothing closed: no widget was chosen.";
        w.visible = false;
        return w.kind.label + " closed. It stays in the Widget Studio, switched off.";
    }
}
