package com.dsx.widgets;

import com.dsx.i18n.T;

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
        if (w == null) return T.t("Nothing changed: no widget was chosen.");
        w.pinned = pinned;
        return pinned ? T.fmt("Pinned {0}.", w.kind.label) : T.fmt("Unpinned {0}.", w.kind.label);
    }

    /**
     * Pass-through makes the window ignore the mouse. {@code applied} is what the platform actually managed, so a
     * refusal leaves the widget taking the mouse and says why.
     */
    public static String setPassThrough(Widget w, boolean through, boolean applied, String why) {
        if (w == null) return T.t("Nothing changed: no widget was chosen.");
        if (through && !applied) {
            w.passThrough = false;
            return T.fmt("{0} still takes the mouse: {1}", w.kind.label, why == null || why.isBlank()
                    ? T.t("this machine did not accept the change.") : why);
        }
        w.passThrough = through;
        return through ? T.fmt("{0} now passes clicks through to what is underneath it.", w.kind.label)
                : T.fmt("{0} takes the mouse again.", w.kind.label);
    }

    /** Close hides the widget and keeps it in the studio, so it can be brought back without losing its place. */
    public static String close(Widget w) {
        if (w == null) return T.t("Nothing closed: no widget was chosen.");
        w.visible = false;
        return T.fmt("{0} closed. It stays in the Widget Studio, switched off.", w.kind.label);
    }
}
