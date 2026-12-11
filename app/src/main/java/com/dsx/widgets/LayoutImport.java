package com.dsx.widgets;

import com.dsx.core.Json;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A layout file, read as a list of entries or refused with a reason. Never half-read.
 *
 * <p>The import used to ask one question - "is this a JSON array with at least one object?" - and then copy x/y/w/h
 * straight out of the file with {@code Json.dbl(m, "w", 200)}. A hand-edited layout could set a widget to a negative,
 * NaN or 1e9-pixel size and that value reached {@code Stage.setWidth}. An entry that was not an object was dropped
 * without a word, and the count that decided whether the file was usable came from a stricter parser than the one that
 * read it, so the two could disagree about the same text.
 *
 * <p>So the file is read once, by one parser, and either every entry is usable or the whole file is refused with the
 * entry and the value that made it unusable. Nothing is dropped quietly: an entry silently missing from an imported
 * layout looks exactly like a panel the person never had.
 *
 * <p>Sizes are also clamped here, at the point where a number from a file becomes a window size, because a clamp that
 * lives only in the importer leaves every other way of writing a record unclamped.
 */
public final class LayoutImport {

    /** The smallest window worth having, and the largest one that is still a window rather than a mistake. */
    public static final double MIN_SIZE = 40, MAX_SIZE = 4000;
    /** A position this far out is not a position: it is a corrupt number that would put the panel nowhere. */
    public static final double MAX_POSITION = 100000;

    private LayoutImport() {
    }

    /** One entry of a layout file, as the file states it. */
    public static final class Entry {
        public String id = "", kind = "panel", label = "Panel";
        public double x = 40, y = 40, w = 200, h = 120;
    }

    /** Either the entries or the reason the file is refused. Never both, never neither. */
    public static final class Result {
        public final List<Entry> entries = new ArrayList<>();
        public String refusal = "";

        public boolean refused() {
            return !refusal.isBlank();
        }
    }

    /**
     * Reads a layout file. A refusal names the entry and the value, because "the file is invalid" leaves a person with
     * nothing to fix.
     *
     * <p>A size outside [MIN_SIZE, MAX_SIZE] is refused here rather than clamped. This is the import and saved-layout
     * path, where the number came from a file somebody wrote or an older build produced: silently turning 4000 into
     * 200 would import a layout the file does not describe and report success for it. The refusal names the entry and
     * the number so the file can be fixed.
     *
     * <p>That is deliberately not what {@link #size(double, double)} does, and the two are not made to agree. {@code
     * size} clamps, because it sits where a window is actually built or placed, and there the choice is a window
     * within bounds or no window at all. Refusing there would take a page away from a person over a number they never
     * typed. So: strict where a file is read, clamped where a window is made. Do not "fix" one to match the other;
     * the difference is the decision.
     */
    public static Result read(String json) {
        Result out = new Result();
        Object parsed;
        try {
            parsed = Json.parseArrayStrict(json);
        } catch (Exception notAnArray) {
            out.refusal = "the file is not a list of layout entries";
            return out;
        }
        if (!(parsed instanceof List<?> list) || list.isEmpty()) {
            out.refusal = "the file is not a list of layout entries";
            return out;
        }
        for (int i = 0; i < list.size(); i++) {
            if (!(list.get(i) instanceof Map)) {
                out.refusal = "entry " + (i + 1) + " is not a layout entry";
                out.entries.clear();
                return out;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) list.get(i);
            Entry e = new Entry();
            e.id = Json.str(m, "id", e.id);
            e.kind = Json.str(m, "kind", e.kind);
            e.label = Json.str(m, "label", e.label);
            String bad = "";
            double x = number(m, "x", Double.NaN), y = number(m, "y", Double.NaN);
            double w = number(m, "w", Double.NaN), h = number(m, "h", Double.NaN);
            if (Double.isNaN(x) || Math.abs(x) > MAX_POSITION) bad = "x = " + show(m.get("x"));
            else if (Double.isNaN(y) || Math.abs(y) > MAX_POSITION) bad = "y = " + show(m.get("y"));
            else if (!usable(w)) bad = "w = " + show(m.get("w"));
            else if (!usable(h)) bad = "h = " + show(m.get("h"));
            if (!bad.isBlank()) {
                out.refusal = "entry " + (i + 1) + " has a size or position that cannot be used: " + bad;
                out.entries.clear();
                return out;
            }
            e.x = x;
            e.y = y;
            e.w = size(w, 200);
            e.h = size(h, 120);
            out.entries.add(e);
        }
        return out;
    }

    /** A number from a file as a double, or NaN when the file does not state one that can be used. */
    private static double number(Map<String, Object> m, String key, double fallback) {
        Object v = m.get(key);
        if (v instanceof Number n) return n.doubleValue();
        if (v instanceof String s) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException notANumber) {
                return fallback;
            }
        }
        return fallback;
    }

    /** Whether a size from a file can become a window at all: a real number, positive, and within the largest allowed. */
    private static boolean usable(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v) && v >= MIN_SIZE && v <= MAX_SIZE;
    }

    /** The value as the file stated it, so a refusal can name it instead of describing it. */
    private static String show(Object v) {
        if (v == null) return "nothing";
        if (v instanceof Number n) return n.toString();
        return "\"" + v + "\"";
    }

    /**
     * A window size that can be used, from any number that reaches one. This is the last line of defence: every caller
     * that turns a stored or imported number into a window size goes through it, so a record written by an older build
     * or edited by hand cannot size a window past the screen.
     *
     * <p>It clamps; {@link #read(String)} refuses. That split is intentional and is explained on {@code read}: a file
     * is held to what it says, a window is always produced. A caller that needs to report a bad number rather than
     * absorb it reads the file through {@code read} instead of passing the number here.
     */
    public static double size(double v, double fallback) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return fallback;
        if (v < MIN_SIZE) return MIN_SIZE;
        if (v > MAX_SIZE) return MAX_SIZE;
        return v;
    }
}
