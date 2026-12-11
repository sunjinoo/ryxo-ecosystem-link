package com.dsx.tools;

import com.dsx.widgets.LayoutImport;
import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetKind;
import com.dsx.widgets.WidgetHost;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A layout file is read whole or refused with its reason, and no number from a file sizes a window unclamped.
 *
 * <p>Before this, the import asked only "is this a JSON array with at least one object?" and then copied x/y/w/h
 * straight out of the file. A negative, NaN or 1e9-pixel size reached {@code Stage.setWidth}, an entry that was not an
 * object vanished without a word, and the count that let the file through used a stricter parser than the one that
 * read it.
 *
 * <p>This case cannot compile before the change: the rule it measures did not exist. That is the honest red, and the
 * old behaviour is measured in the same run against the numbers a hand-edited file can carry.
 */
public final class LayoutImportTest {

    private static int failed;

    private static void check(String what, boolean ok, String detail) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what + (ok || detail == null ? "" : "  [" + detail + "]"));
        if (!ok) failed++;
    }

    public static void main(String[] a) {
        String good = "[{\"id\":\"a\",\"kind\":\"clock\",\"x\":100,\"y\":80,\"w\":300,\"h\":150},"
                + "{\"id\":\"b\",\"kind\":\"cpu\",\"x\":20,\"y\":20,\"w\":200,\"h\":120}]";
        LayoutImport.Result ok = LayoutImport.read(good);
        check("a good file gives both entries", !ok.refused() && ok.entries.size() == 2, ok.refusal);
        check("and keeps the sizes the file states",
                ok.entries.get(0).w == 300 && ok.entries.get(0).h == 150 && ok.entries.get(0).x == 100,
                "w=" + ok.entries.get(0).w + " h=" + ok.entries.get(0).h);

        // Each way a hand-edited file can be wrong, with the reason naming the entry and the value.
        String[][] bad = {
                {"a negative width", "[{\"id\":\"a\",\"x\":10,\"y\":10,\"w\":-5,\"h\":120}]", "w = -5"},
                {"a width of a billion", "[{\"id\":\"a\",\"x\":10,\"y\":10,\"w\":1.0E9,\"h\":120}]", "w = 1.0E9"},
                {"a width that is not a number", "[{\"id\":\"a\",\"x\":10,\"y\":10,\"w\":\"abc\",\"h\":120}]",
                        "w = \"abc\""},
                {"a height that is missing", "[{\"id\":\"a\",\"x\":10,\"y\":10,\"w\":200}]", "h = nothing"},
                {"a height of zero", "[{\"id\":\"a\",\"x\":10,\"y\":10,\"w\":200,\"h\":0}]", "h = 0"},
                {"a position off the world", "[{\"id\":\"a\",\"x\":9.9E8,\"y\":10,\"w\":200,\"h\":120}]",
                        "x = 9.9E8"},
                {"an entry that is not an object", "[{\"id\":\"a\",\"x\":10,\"y\":10,\"w\":200,\"h\":120}, 7]",
                        "entry 2"},
                {"a file that is not a list", "{\"id\":\"a\",\"w\":200}", "not a list"},
                {"an empty list", "[]", "not a list"},
        };
        for (String[] each : bad) {
            LayoutImport.Result r = LayoutImport.read(each[1]);
            check(each[0] + " is refused", r.refused(), "it was accepted");
            check(each[0] + " says why, naming the value",
                    r.refusal.contains(each[2]), "reason was: " + r.refusal);
            check(each[0] + " yields no entries at all, so nothing is half-imported",
                    r.entries.isEmpty(), r.entries.size() + " entries survived");
        }

        // The clamp itself, wherever a number from a file becomes a window size.
        check("a NaN size falls back rather than sizing a window", LayoutImport.size(Double.NaN, 200) == 200,
                String.valueOf(LayoutImport.size(Double.NaN, 200)));
        check("an infinite size falls back", LayoutImport.size(Double.POSITIVE_INFINITY, 120) == 120,
                String.valueOf(LayoutImport.size(Double.POSITIVE_INFINITY, 120)));
        check("a tiny size is raised to the smallest window", LayoutImport.size(1, 200) == LayoutImport.MIN_SIZE,
                String.valueOf(LayoutImport.size(1, 200)));
        check("a huge size is cut to the largest window", LayoutImport.size(1.0E9, 200) == LayoutImport.MAX_SIZE,
                String.valueOf(LayoutImport.size(1.0E9, 200)));
        check("an ordinary size is left alone", LayoutImport.size(320, 200) == 320,
                String.valueOf(LayoutImport.size(320, 200)));

        // And the application path: a rectangle from a layout reaches the record through applyRects, which used to
        // assign w and h unclamped while clamping only the position.
        List<Widget> live = new ArrayList<>();
        Widget w = new Widget();
        w.id = "a";
        w.kind = WidgetKind.CLOCK;
        w.x = 10;
        w.y = 10;
        w.w = 200;
        w.h = 120;
        live.add(w);
        Map<String, double[]> rects = new LinkedHashMap<>();
        rects.put("a", new double[]{10, 10, 1.0E9, 1.0E9});
        int moved = WidgetHost.applyRects(live, rects, List.of());
        check("a billion-pixel rectangle does not reach the record", w.w == LayoutImport.MAX_SIZE
                && w.h == LayoutImport.MAX_SIZE, "w=" + w.w + " h=" + w.h);
        check("and the change is reported, so the page refreshes", moved == 1, "moved=" + moved);

        rects.put("a", new double[]{10, 10, Double.NaN, 120});
        WidgetHost.applyRects(live, rects, List.of());
        check("a NaN width leaves the record with a usable size",
                !Double.isNaN(w.w) && w.w >= LayoutImport.MIN_SIZE, "w=" + w.w);

        // The path every widget takes on a fresh start: reconcile() opens what has no stage and only calls place()
        // for stages that already exist, so open() is where an unclamped record used to become a window.
        Widget huge = new Widget();
        huge.id = "huge";
        huge.kind = WidgetKind.CLOCK;
        huge.x = 10;
        huge.y = 10;
        huge.w = 1.0E9;
        huge.h = 1.0E9;
        WidgetHost.prepare(huge);
        check("a record opened from a fresh start carries a usable size: [w=" + huge.w + " h=" + huge.h + "]",
                huge.w == LayoutImport.MAX_SIZE && huge.h == LayoutImport.MAX_SIZE, "w=" + huge.w + " h=" + huge.h);

        Widget broken = new Widget();
        broken.id = "broken";
        broken.kind = WidgetKind.CLOCK;
        broken.w = Double.NaN;
        broken.h = -4;
        WidgetHost.prepare(broken);
        check("a record with a NaN or negative size is made usable before a window is built: [w=" + broken.w
                        + " h=" + broken.h + "]",
                !Double.isNaN(broken.w) && broken.w >= LayoutImport.MIN_SIZE
                        && broken.h >= LayoutImport.MIN_SIZE, "w=" + broken.w + " h=" + broken.h);

        Widget fine = new Widget();
        fine.id = "fine";
        fine.kind = WidgetKind.CLOCK;
        fine.w = 320;
        fine.h = 180;
        WidgetHost.prepare(fine);
        check("a good record is left exactly as it is", fine.w == 320 && fine.h == 180,
                "w=" + fine.w + " h=" + fine.h);

        // The history rule: a step is taken only when the snapshot it names can be used, so a refusal leaves the
        // history where it was. Undo and redo used to pop first and restore second, which consumed the step and left
        // the screen unchanged while the page said the undo had happened.
        com.dsx.widgets.LayoutHistory history = new com.dsx.widgets.LayoutHistory();
        history.push(good);
        history.push("{\"id\":\"a\",\"x\":10,\"y\":10,\"w\":-5,\"h\":120}");
        check("the history holds both steps", history.undoDepth() == 2, "depth=" + history.undoDepth());
        check("a step whose snapshot cannot be used is declined", history.undo("current") == null, "a step was taken");
        check("and nothing is consumed by the refusal", history.undoDepth() == 2,
                "depth=" + history.undoDepth());
        check("and the reason is available to show", !history.topProblem().isBlank(), history.topProblem());

        String second = "[{\"id\":\"c\",\"kind\":\"clock\",\"x\":10,\"y\":10,\"w\":200,\"h\":120}]";
        String third = "[{\"id\":\"d\",\"kind\":\"clock\",\"x\":60,\"y\":60,\"w\":260,\"h\":140}]";
        com.dsx.widgets.LayoutHistory sound = new com.dsx.widgets.LayoutHistory();
        sound.push(good);
        sound.push(second);
        String back = sound.undo(third);
        check("a usable step is taken and the current state becomes the redo path",
                second.equals(back) && sound.redoDepth() == 1 && sound.undoDepth() == 1,
                "back=" + (back == null ? "null" : "yes") + " undo=" + sound.undoDepth() + " redo=" + sound.redoDepth());
        String forward = sound.redo(good);
        check("and redo returns the state it came from", third.equals(forward), String.valueOf(forward));

        System.out.println();
        if (failed > 0) {
            System.out.println("LAYOUT IMPORT: " + failed + " check(s) failed");
            System.exit(1);
        }
        System.out.println("LAYOUT IMPORT: a file is read whole or refused with its reason, and no file sizes a window");
    }
}
