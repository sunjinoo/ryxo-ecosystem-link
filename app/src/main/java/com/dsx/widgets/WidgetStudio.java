package com.dsx.widgets;


import com.dsx.i18n.T;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The logic behind the Widget Studio: what is on the desktop, how big each one is and where it sits.
 *
 * <p>Everything here works on the same {@link Widget} records the desktop itself reads, so a change made in the
 * studio is a change to the real widget and not to a copy of one. There is no JavaFX in this class on purpose: the
 * page is a thin shell over it, and every rule below is checked headlessly by WidgetStudioTest.
 */
public final class WidgetStudio {

    /** The range a widget may be given. Below this the content cannot be drawn; above it a widget is a window. */
    public static final double MIN_W = 140, MIN_H = 90, MAX_W = 900, MAX_H = 600;
    /** Space left between widgets when they are tidied, and between them and the screen edge. */
    public static final double GAP = 16, MARGIN = 24;

    /** Where the widgets live: the same list the desktop renders, and the call that saves it. */
    public interface Store {
        List<Widget> widgets();
        void save();
    }

    /** The part of the screen a widget may be placed on, in screen coordinates. */
    public interface Screen {
        double x();
        double y();
        double width();
        double height();
    }

    private final Store store;
    private final Screen screen;

    public WidgetStudio(Store store, Screen screen) {
        this.store = store;
        this.screen = screen;
    }

    public List<Widget> widgets() { return store.widgets(); }

    /** Adds one widget of a kind, if that kind can exist in this build. */
    public String add(WidgetKind kind) {
        if (kind == null) return T.t("Nothing added: no kind was chosen.");
        if (!kind.functional) {
            return T.fmt("Nothing added: {0} cannot exist in this build. {1}", kind.label, kind.description);
        }
        Widget w = new Widget();
        w.id = nextId(kind);
        w.kind = kind;
        w.w = 260;
        w.h = 150;
        w.x = screen.x() + MARGIN;
        w.y = screen.y() + MARGIN;
        w.visible = true;
        store.widgets().add(w);
        store.save();
        return T.fmt("Added {0} at {1},{2}.", kind.label, num(w.x), num(w.y));
    }

    /** Sets a widget's size, clamped to what can actually be drawn, and says when it clamped. */
    public String resize(Widget w, double width, double height) {
        if (w == null) return T.t("Nothing resized: no widget was chosen.");
        double askedW = width, askedH = height;
        w.w = clamp(width, MIN_W, MAX_W);
        w.h = clamp(height, MIN_H, MAX_H);
        store.save();
        boolean clamped = w.w != askedW || w.h != askedH;
        if (!clamped) return T.fmt("Size set to {0} x {1}.", num(w.w), num(w.h));
        return T.fmt("Size set to {0} x {1} (asked for {2} x {3}; the range is {4} x {5} to {6} x {7}).",
                num(w.w), num(w.h), num(askedW), num(askedH),
                num(MIN_W), num(MIN_H), num(MAX_W), num(MAX_H));
    }

    /** Copies a widget, offset so the copy is visible beside it. */
    public String duplicate(Widget w) {
        if (w == null) return T.t("Nothing duplicated: no widget was chosen.");
        Widget copy = new Widget();
        copy.id = nextId(w.kind);
        copy.kind = w.kind;
        copy.w = w.w;
        copy.h = w.h;
        copy.x = w.x + 24;
        copy.y = w.y + 24;
        copy.visible = true;
        copy.text = w.text;
        store.widgets().add(copy);
        store.save();
        return T.fmt("Copied {0} to a second widget.", w.kind.label);
    }

    public String remove(Widget w) {
        if (w == null) return T.t("Nothing removed: no widget was chosen.");
        boolean gone = store.widgets().remove(w);
        if (!gone) return T.t("Nothing removed: that widget is not on the desktop.");
        store.save();
        return T.fmt("Removed {0}.", w.kind.label);
    }

    public String setVisible(Widget w, boolean visible) {
        if (w == null) return T.t("Nothing changed: no widget was chosen.");
        w.visible = visible;
        store.save();
        return visible ? T.fmt("{0} shown.", w.kind.label) : T.fmt("{0} hidden.", w.kind.label);
    }

    /** The same size for every widget of one kind. */
    public String applySize(WidgetKind kind, double width, double height) {
        if (kind == null) return T.t("Nothing resized: no kind was chosen.");
        double w2 = clamp(width, MIN_W, MAX_W);
        double h2 = clamp(height, MIN_H, MAX_H);
        int n = 0;
        for (Widget w : store.widgets()) {
            if (w.kind == kind) { w.w = w2; w.h = h2; n++; }
        }
        if (n == 0) return T.fmt("Nothing resized: there is no {0} on the desktop.", kind.label);
        store.save();
        return n == 1 ? T.fmt("Resized {0} {1} to {2} x {3}.", n, kind.label, num(w2), num(h2))
                : T.fmt("Resized {0} {1} widgets to {2} x {3}.", n, kind.label, num(w2), num(h2));
    }

    /**
     * Lays the visible widgets out in columns against the right edge of the screen, top to bottom, then a new
     * column to the left when the column runs out of height. Returns the bounds it used, so the report can be
     * checked against the screen the person is actually looking at.
     */
    public String tidy() {
        List<Widget> visible = new ArrayList<>();
        for (Widget w : store.widgets()) if (w.visible) visible.add(w);
        if (visible.isEmpty()) return T.t("Nothing to tidy: no widget is showing.");
        double screenRight = screen.x() + screen.width();
        double screenBottom = screen.y() + screen.height();
        double columnX = screenRight - MARGIN;
        double y = screen.y() + MARGIN;
        int placed = 0;
        for (Widget w : visible) {
            if (columnX - w.w < screen.x()) {
                return T.fmt("Placed {0} of {1}: the screen is not wide enough for another column at {2} px.",
                        placed, visible.size(), num(screen.width()));
            }
            if (y + w.h > screenBottom - MARGIN) {
                columnX -= (w.w + GAP);
                y = screen.y() + MARGIN;
                if (columnX - w.w < screen.x()) {
                    return T.fmt("Placed {0} of {1}: the screen is not wide enough for another column.",
                            placed, visible.size());
                }
            }
            w.x = columnX - w.w;
            w.y = y;
            y += w.h + GAP;
            placed++;
        }
        store.save();
        return placed == 1
                ? T.fmt("Tidied 1 widget against the right edge of {0} x {1} at {2},{3}.",
                        num(screen.width()), num(screen.height()), num(screen.x()), num(screen.y()))
                : T.fmt("Tidied {0} widgets against the right edge of {1} x {2} at {3},{4}.",
                        placed, num(screen.width()), num(screen.height()), num(screen.x()), num(screen.y()));
    }

    /** One plain sentence about what is on the desktop, for the top of the page. */
    public String summary() {
        List<Widget> all = store.widgets();
        if (all.isEmpty()) return T.t("No widgets on the desktop yet.");
        int showing = 0;
        StringBuilder kinds = new StringBuilder();
        for (Widget w : all) {
            if (w.visible) showing++;
            if (kinds.indexOf(w.kind.label) < 0) {
                if (kinds.length() > 0) kinds.append(", ");
                kinds.append(w.kind.label);
            }
        }
        return all.size() == 1
                ? T.fmt("{0} widget, {1} showing: {2}.", all.size(), showing, kinds)
                : T.fmt("{0} widgets, {1} showing: {2}.", all.size(), showing, kinds);
    }

    private String nextId(WidgetKind kind) {
        String base = kind.name().toLowerCase(Locale.ROOT);
        int n = 1;
        while (idTaken(base + "-" + n)) n++;
        return base + "-" + n;
    }

    private boolean idTaken(String id) {
        for (Widget w : store.widgets()) if (id.equals(w.id)) return true;
        return false;
    }

    private static double clamp(double v, double lo, double hi) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return lo;
        return Math.max(lo, Math.min(hi, v));
    }

    private static String num(double v) {
        if (v == Math.rint(v)) return String.valueOf((long) v);
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
