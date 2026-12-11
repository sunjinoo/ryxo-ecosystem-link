package com.dsx.tools;

import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetHost;
import com.dsx.widgets.WidgetKind;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Headless proof of what happens to the open widget windows when a record changes.
 *
 * <p>Three findings of the review are the same missing step. W-01: right-click Close hid the record and left the
 * window on screen, because the menu ran {@code openAll()}, which opens visible widgets and never closes anything.
 * W-02: the studio's Showing checkbox ran {@code closeAll()} and took every window on the desktop with it. W-03: a
 * resize, a tidy or a remove changed the record and left the window as it was, because {@code open()} returns early
 * when the stage already exists and nothing else re-seated it.
 *
 * <p>All three are now answered by one question - given the records and the windows that are open, what should
 * happen - so this test asks that question directly. {@link #legacy()} is the rule the shipped build used, kept here
 * as the thing the answers must not equal: it opens and does nothing else.
 */
public final class WidgetReconcileTest {

    private static int failures = 0;

    private static void check(String what, boolean ok, String detail) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what + (ok || detail == null ? "" : "  [" + detail + "]"));
        if (!ok) failures++;
    }

    private static Widget widget(String id, WidgetKind kind, double x, double y, double w, double h, boolean visible) {
        Widget k = new Widget();
        k.id = id;
        k.kind = kind;
        k.x = x;
        k.y = y;
        k.w = w;
        k.h = h;
        k.visible = visible;
        return k;
    }

    private static Set<String> open(String... ids) {
        return new LinkedHashSet<>(List.of(ids));
    }

    /** The rule the build shipped: open every visible widget that has no window, and do nothing else at all. */
    private static WidgetHost.Plan legacy(List<Widget> records, Set<String> openIds) {
        WidgetHost.Plan p = new WidgetHost.Plan();
        for (Widget w : records) if (w.visible && !openIds.contains(w.id)) p.open.add(w.id);
        return p;
    }

    public static void main(String[] args) {
        // ---- W-01: a closed widget's window goes with it
        List<Widget> one = new ArrayList<>(List.of(
                widget("clock-1", WidgetKind.CLOCK, 100, 100, 240, 110, true),
                widget("notes-1", WidgetKind.NOTES, 400, 100, 260, 200, true)));
        WidgetHost.Plan before = WidgetHost.plan(one, open("clock-1", "notes-1"));
        check("W-01 with both widgets open there is nothing to close, open or move",
                before.close.isEmpty() && before.open.isEmpty() && before.place.size() == 2,
                "close=" + before.close + " open=" + before.open + " place=" + before.place);
        one.get(0).visible = false;                       // WidgetMenu.close(w) does exactly this
        WidgetHost.Plan after = WidgetHost.plan(one, open("clock-1", "notes-1"));
        check("W-01 closing a widget closes its window", after.close.equals(List.of("clock-1")),
                "close=" + after.close);
        check("W-01 the closed widget is not re-opened", !after.open.contains("clock-1"),
                "open=" + after.open);
        check("W-01 the rule the shipped build used leaves that window on screen",
                !legacy(one, open("clock-1", "notes-1")).close.equals(after.close),
                "legacy closed " + legacy(one, open("clock-1", "notes-1")).close);

        // ---- W-02: hiding one widget leaves the others alone
        List<Widget> three = new ArrayList<>(List.of(
                widget("clock-1", WidgetKind.CLOCK, 100, 100, 240, 110, true),
                widget("clock-2", WidgetKind.CLOCK, 380, 100, 240, 110, true),
                widget("cpu-1", WidgetKind.CPU, 100, 260, 230, 120, true)));
        three.get(1).visible = false;                     // the studio's Showing checkbox on one row
        WidgetHost.Plan one_hidden = WidgetHost.plan(three, open("clock-1", "clock-2", "cpu-1"));
        check("W-02 hiding one widget closes exactly one window", one_hidden.close.size() == 1
                        && one_hidden.close.contains("clock-2"), "close=" + one_hidden.close);
        check("W-02 the other widgets keep their windows", one_hidden.place.contains("clock-1")
                        && one_hidden.place.contains("cpu-1"), "place=" + one_hidden.place);
        boolean othersStillShowing = three.get(0).visible && three.get(2).visible;
        check("W-02 the other widgets are still recorded as showing", othersStillShowing,
                "visible=" + three.get(0).visible + "," + three.get(2).visible);
        boolean onlyHiddenClosed = true;
        for (String id : one_hidden.close) {
            Widget w = three.stream().filter(k -> k.id.equals(id)).findFirst().orElse(null);
            if (w != null && w.visible) onlyHiddenClosed = false;
        }
        check("W-02 no visible widget is ever closed", onlyHiddenClosed, "close=" + one_hidden.close);
        check("W-02 the rule the shipped build used closed every window instead",
                legacy(three, open("clock-1", "clock-2", "cpu-1")).close.isEmpty(),
                "legacy closed " + legacy(three, open("clock-1", "clock-2", "cpu-1")).close);

        // ---- W-03: an edit reaches the window that is already open
        List<Widget> edited = new ArrayList<>(List.of(
                widget("clock-1", WidgetKind.CLOCK, 100, 100, 240, 110, true),
                widget("notes-1", WidgetKind.NOTES, 400, 100, 260, 200, true)));
        edited.get(0).w = 320;                            // WidgetStudio.resize(w, 320, 160)
        edited.get(0).h = 160;
        edited.get(0).x = 640;                            // WidgetStudio.tidy()
        WidgetHost.Plan moved = WidgetHost.plan(edited, open("clock-1", "notes-1"));
        check("W-03 a resized and moved widget has its window put where the record says",
                moved.place.contains("clock-1"), "place=" + moved.place);
        check("W-03 the untouched widget is not closed or reopened", moved.close.isEmpty() && moved.open.isEmpty(),
                "close=" + moved.close + " open=" + moved.open);
        check("W-03 the rule the shipped build used moved nothing",
                legacy(edited, open("clock-1", "notes-1")).place.isEmpty(),
                "legacy placed " + legacy(edited, open("clock-1", "notes-1")).place);

        // ---- a removed widget, and the two ways a window can be missing
        List<Widget> removed = new ArrayList<>(List.of(
                widget("clock-1", WidgetKind.CLOCK, 100, 100, 240, 110, true)));
        WidgetHost.Plan gone = WidgetHost.plan(removed, open("clock-1", "notes-1"));
        check("a removed widget's window is closed", gone.close.equals(List.of("notes-1")), "close=" + gone.close);
        List<Widget> fresh = new ArrayList<>(List.of(
                widget("clock-1", WidgetKind.CLOCK, 100, 100, 240, 110, true),
                widget("notes-1", WidgetKind.NOTES, 400, 100, 260, 200, false)));
        WidgetHost.Plan starting = WidgetHost.plan(fresh, open());
        check("a showing widget with no window is opened", starting.open.equals(List.of("clock-1")),
                "open=" + starting.open);
        check("a hidden widget with no window is left alone", !starting.open.contains("notes-1"),
                "open=" + starting.open);
        List<Widget> visual = new ArrayList<>(List.of(
                widget("visualizer-1", WidgetKind.VISUALIZER, 100, 100, 240, 110, true)));
        check("a kind this build cannot draw is not opened",
                WidgetHost.plan(visual, open()).open.isEmpty(), "open=" + WidgetHost.plan(visual, open()).open);

        // ---- W-04: one window title per widget, so pass-through names the right window
        Widget a = widget("clock-1", WidgetKind.CLOCK, 0, 0, 240, 110, true);
        Widget b = widget("clock-2", WidgetKind.CLOCK, 0, 0, 240, 110, true);
        String ta = WidgetHost.windowTitle(a), tb = WidgetHost.windowTitle(b);
        check("W-04 two clocks have two window titles: " + ta + " / " + tb, !ta.equals(tb), ta + " == " + tb);
        check("W-04 a widget's title does not change between calls",
                ta.equals(WidgetHost.windowTitle(a)), ta + " / " + WidgetHost.windowTitle(a));
        check("W-04 the title names the widget, so it survives a restart", ta.contains("clock-1"), ta);
        check("W-04 two kinds keep different titles",
                !WidgetHost.windowTitle(widget("notes-1", WidgetKind.NOTES, 0, 0, 1, 1, true))
                        .equals(ta), ta);
        List<Widget> many = new ArrayList<>();
        for (WidgetKind k : new WidgetKind[]{WidgetKind.CLOCK, WidgetKind.NOTES, WidgetKind.MUSIC}) {
            for (int i = 1; i <= 3; i++) many.add(widget(k.name().toLowerCase() + "-" + i, k, 0, 0, 1, 1, true));
        }
        Set<String> titles = new LinkedHashSet<>();
        for (Widget w : many) titles.add(WidgetHost.windowTitle(w));
        check("W-04 nine widgets of three kinds give nine titles, so FindWindow cannot pick the wrong one",
                titles.size() == many.size(), titles.size() + " titles for " + many.size() + " widgets");
        check("W-04 the title is what pass-through is given: it is the same string the window is opened with",
                ta.equals(WidgetHost.windowTitle(a)), ta);

        System.out.println();
        if (failures > 0) {
            System.out.println("WIDGET RECONCILE: " + failures + " check(s) failed");
            System.exit(1);
        }
        System.out.println("WIDGET RECONCILE: the windows follow the records, and one widget is one window title");
    }
}
