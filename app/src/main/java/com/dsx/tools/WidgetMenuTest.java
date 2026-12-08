package com.dsx.tools;

import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetKind;
import com.dsx.widgets.WidgetMenu;

/** Headless proof of the widget right-click rules: close, pin, and a pass-through that only records what happened. */
public final class WidgetMenuTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) {
        Widget w = new Widget();
        w.kind = WidgetKind.CLOCK;
        w.id = "clock-1";

        check("a new widget is pinned and takes the mouse", w.pinned && !w.passThrough);

        String unpinned = WidgetMenu.setPinned(w, false);
        check("unpinning says so: " + unpinned, !w.pinned && unpinned.startsWith("Unpinned"));
        WidgetMenu.setPinned(w, true);
        check("pinning comes back", w.pinned);

        String refused = WidgetMenu.setPassThrough(w, true, false, "this machine does not do it");
        check("a refused pass-through leaves the widget taking the mouse: " + refused,
                !w.passThrough && refused.contains("still takes the mouse"));
        check("the refusal says why: " + refused, refused.contains("this machine does not do it"));

        String applied = WidgetMenu.setPassThrough(w, true, true, "");
        check("an applied pass-through is recorded: " + applied, w.passThrough);
        String back = WidgetMenu.setPassThrough(w, false, true, "");
        check("turning it off takes the mouse back: " + back, !w.passThrough && back.contains("takes the mouse again"));

        String closed = WidgetMenu.close(w);
        check("closing hides the widget but keeps it: " + closed, !w.visible && closed.contains("stays in the Widget Studio"));

        // the saved shape has to carry both states, or a widget comes back pinned after being unpinned
        w.pinned = false;
        w.passThrough = true;
        Widget again = Widget.fromMap(w.toMap());
        check("pinned survives a save and reload", !again.pinned);
        check("pass-through survives a save and reload", again.passThrough);
        check("the kind survives too", again.kind == WidgetKind.CLOCK);

        System.out.println(failures == 0 ? "WidgetMenuTest: all checks passed" : "WidgetMenuTest: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }
}
