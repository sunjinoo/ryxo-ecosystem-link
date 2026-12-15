package com.dsx.tools;

import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetKind;
import com.dsx.widgets.WidgetStudio;

import java.util.ArrayList;
import java.util.List;

/**
 * Headless proof of the Widget Studio rules: what may be added, what a size is clamped to, how a duplicate is made,
 * how tidying places widgets on a real screen, and what the studio says when it refuses. No JavaFX and no windows,
 * because the rules live in WidgetStudio and the page is only a shell over them.
 */
public final class WidgetStudioTest {

    private static int failures = 0;

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
        return ok ? 0 : 1;
    }

    private static final class Store implements WidgetStudio.Store {
        final List<Widget> list = new ArrayList<>();
        int saves = 0;
        @Override public List<Widget> widgets() { return list; }
        @Override public void save() { saves++; }
    }

    private static final class Fixed implements WidgetStudio.Screen {
        final double w, h;
        Fixed(double w, double h) { this.w = w; this.h = h; }
        @Override public double x() { return 0; }
        @Override public double y() { return 0; }
        @Override public double width() { return w; }
        @Override public double height() { return h; }
    }

    public static void main(String[] args) {
        Store store = new Store();
        WidgetStudio studio = new WidgetStudio(store, new Fixed(1920, 1080));

        String added = studio.add(WidgetKind.CLOCK);
        failures += check("adding a clock puts one widget on the desktop: " + added, store.list.size() == 1);
        failures += check("adding saves the desktop: " + store.saves, store.saves == 1);
        failures += check("a new widget has an id of its own: " + store.list.get(0).id,
                !store.list.get(0).id.isBlank());

        int before = store.list.size();
        String refused = studio.add(WidgetKind.VISUALIZER);
        failures += check("a kind this build cannot draw is refused rather than added: " + refused,
                store.list.size() == before && refused.startsWith("Nothing added"));
        failures += check("the refusal says why: " + refused, refused.contains("cannot exist in this build"));

        String music = studio.add(WidgetKind.MUSIC);
        failures += check("the media widget can be added now that it reads a real player: " + music,
                store.list.size() == before + 1 && music.startsWith("Added"));
        store.list.remove(store.list.size() - 1);

        Widget clock = store.list.get(0);
        String small = studio.resize(clock, 20, 20);
        failures += check("a size below the range is clamped up: " + small,
                clock.w == WidgetStudio.MIN_W && clock.h == WidgetStudio.MIN_H);
        failures += check("the clamp is stated, not hidden: " + small, small.contains("asked for"));
        String huge = studio.resize(clock, 5000, 5000);
        failures += check("a size above the range is clamped down: " + huge,
                clock.w == WidgetStudio.MAX_W && clock.h == WidgetStudio.MAX_H);
        String normal = studio.resize(clock, 300, 180);
        failures += check("a size inside the range is taken as asked: " + normal,
                clock.w == 300 && clock.h == 180 && !normal.contains("asked for"));

        studio.duplicate(clock);
        failures += check("duplicating adds a second widget", store.list.size() == 2);
        failures += check("the copy has its own id: " + store.list.get(1).id,
                !store.list.get(1).id.equals(clock.id));
        failures += check("the copy is offset so it can be seen", store.list.get(1).x == clock.x + 24);

        studio.add(WidgetKind.CPU);
        studio.add(WidgetKind.NOTES);
        String tidy = studio.tidy();
        boolean inside = true;
        for (Widget w : store.list) {
            if (w.x < 0 || w.y < 0 || w.x + w.w > 1920 || w.y + w.h > 1080) inside = false;
        }
        failures += check("tidying keeps every widget on a 1920x1080 screen: " + tidy, inside);
        failures += check("the tidy report names the screen it used: " + tidy,
                tidy.contains("1920") && tidy.contains("1080"));

        Widget notes = null;
        for (Widget w : store.list) if (w.kind == WidgetKind.NOTES) notes = w;
        failures += check("hiding a widget keeps it on the desktop but not showing",
                studio.setVisible(notes, false).contains("hidden") && !notes.visible);
        failures += check("a hidden widget is left out of the summary's showing count",
                studio.summary().contains("3 showing") || studio.summary().contains("2 showing"));

        String sized = studio.applySize(WidgetKind.CPU, 400, 200);
        boolean allCpu = true;
        for (Widget w : store.list) if (w.kind == WidgetKind.CPU && (w.w != 400 || w.h != 200)) allCpu = false;
        failures += check("resizing by kind reaches every widget of that kind: " + sized, allCpu);

        String removed = studio.remove(notes);
        failures += check("removing takes it off the desktop: " + removed, !store.list.contains(notes));

        // a screen too narrow to hold the widgets must say so instead of stacking them off screen
        Store narrowStore = new Store();
        WidgetStudio narrow = new WidgetStudio(narrowStore, new Fixed(200, 300));
        narrow.add(WidgetKind.CLOCK);
        narrow.add(WidgetKind.CPU);
        String narrowTidy = narrow.tidy();
        failures += check("on a screen too small for the widgets, the report says how many it placed: " + narrowTidy,
                narrowTidy.contains("Placed") && narrowTidy.contains("of 2"));

        // The paths above all fit one column of one screen that starts at 0,0, so three rules the studio relies on
        // were never run: the second column, a monitor that is not at the origin, and what the studio says when a page
        // calls it with nothing chosen. Each check below fails if the rule behind it is taken out.
        Store many = new Store();
        WidgetStudio tall = new WidgetStudio(many, new Fixed(1920, 1080));
        for (int i = 0; i < 7; i++) tall.add(WidgetKind.CLOCK);
        String twoColumns = tall.tidy();
        boolean onScreen = true;
        for (Widget w : many.list) {
            if (w.x < 0 || w.y < 0 || w.x + w.w > 1920 || w.y + w.h > 1080) onScreen = false;
        }
        failures += check("seven widgets on one 1920x1080 screen all stay on it: " + twoColumns, onScreen);
        failures += check("the seventh opens a second column to the left of the first: " + many.list.get(6).x,
                many.list.get(6).x < many.list.get(0).x && many.list.get(6).y == WidgetStudio.MARGIN);
        failures += check("both columns are reported, not just the last one: " + twoColumns,
                twoColumns.contains("Tidied 7 widgets"));

        Store secondMonitor = new Store();
        WidgetStudio right = new WidgetStudio(secondMonitor, new WidgetStudio.Screen() {
            @Override public double x() { return 1920; }
            @Override public double y() { return 0; }
            @Override public double width() { return 1920; }
            @Override public double height() { return 1080; }
        });
        right.add(WidgetKind.CPU);
        right.add(WidgetKind.NOTES);
        String onRight = right.tidy();
        boolean stayedOnSecond = true;
        for (Widget w : secondMonitor.list) {
            if (w.x < 1920 || w.x + w.w > 3840 || w.y < 0 || w.y + w.h > 1080) stayedOnSecond = false;
        }
        failures += check("tidying on a second monitor keeps every widget on that monitor: " + onRight,
                stayedOnSecond);
        failures += check("the tidy report names that monitor's own origin: " + onRight, onRight.contains("at 1920,0"));

        String noKind = studio.add(null);
        failures += check("adding with no kind chosen is refused: " + noKind, noKind.startsWith("Nothing added"));
        String noWidgetResize = studio.resize(null, 300, 200);
        failures += check("resizing with no widget chosen is refused: " + noWidgetResize,
                noWidgetResize.startsWith("Nothing resized"));
        String noWidgetCopy = studio.duplicate(null);
        failures += check("duplicating with no widget chosen is refused: " + noWidgetCopy,
                noWidgetCopy.startsWith("Nothing duplicated"));
        String noWidgetRemove = studio.remove(null);
        failures += check("removing with no widget chosen is refused: " + noWidgetRemove,
                noWidgetRemove.startsWith("Nothing removed"));
        String noWidgetShow = studio.setVisible(null, true);
        failures += check("showing with no widget chosen is refused: " + noWidgetShow,
                noWidgetShow.startsWith("Nothing changed"));
        String noKindSize = studio.applySize(null, 300, 200);
        failures += check("resizing by no kind is refused: " + noKindSize, noKindSize.startsWith("Nothing resized"));
        String absentKind = studio.applySize(WidgetKind.STORAGE, 300, 200);
        failures += check("resizing by a kind that is not on the desktop says so: " + absentKind,
                absentKind.startsWith("Nothing resized") && absentKind.contains("no Storage monitor"));

        // a size that is not a number must not reach a widget: a NaN width would draw nothing and save nothing usable
        Widget sizedNaN = store.list.get(0);
        studio.resize(sizedNaN, Double.NaN, Double.POSITIVE_INFINITY);
        failures += check("a size that is not a number is clamped to the smallest that can be drawn: "
                        + sizedNaN.w + " x " + sizedNaN.h,
                sizedNaN.w == WidgetStudio.MIN_W && sizedNaN.h == WidgetStudio.MIN_H);

        Store empty = new Store();
        WidgetStudio none = new WidgetStudio(empty, new Fixed(1920, 1080));
        failures += check("an empty desktop says it is empty: " + none.summary(),
                none.summary().startsWith("No widgets on the desktop"));
        failures += check("tidying an empty desktop says there is nothing to tidy: " + none.tidy(),
                none.tidy().startsWith("Nothing to tidy"));
        none.add(WidgetKind.CLOCK);
        none.setVisible(empty.list.get(0), false);
        failures += check("a desktop whose widgets are all hidden has nothing to tidy: " + none.tidy(),
                none.tidy().startsWith("Nothing to tidy: no widget is showing"));

        // ids are the desktop's only handle on a widget, so a removed widget's id may be used again but never shared
        Store reuse = new Store();
        WidgetStudio ids = new WidgetStudio(reuse, new Fixed(1920, 1080));
        ids.add(WidgetKind.CLOCK);
        String firstId = reuse.list.get(0).id;
        ids.remove(reuse.list.get(0));
        ids.add(WidgetKind.CLOCK);
        failures += check("the id a removed widget had is free again: " + reuse.list.get(0).id,
                reuse.list.get(0).id.equals(firstId));
        ids.add(WidgetKind.CLOCK);
        failures += check("two widgets on the desktop never share an id: " + reuse.list.get(1).id,
                !reuse.list.get(0).id.equals(reuse.list.get(1).id));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }
}
