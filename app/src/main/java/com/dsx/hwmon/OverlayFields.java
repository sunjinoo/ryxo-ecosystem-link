package com.dsx.hwmon;

import com.dsx.sensors.Reading;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The fields the overlay can show, each one a single metric the user ticks on its own, and the one place that turns
 * a reading into the text of a line.
 *
 * <p>A chosen field always produces a line. A metric with no figure prints the word UNAVAILABLE or NOT SUPPORTED and
 * the short reason, never a zero and never a missing line, so a user who ticked GPU temperature on a machine that
 * cannot read it sees that, instead of wondering whether the overlay is broken. This class has no window code, so
 * it can be tested without a display.
 */
public final class OverlayFields {

    public static final class Field {
        public final String id;
        public final String label;
        /** The metric ids this field reads; the first that has a measured value wins, none invented. */
        public final List<String> metrics;
        /** Metrics read only to complete the line, such as the total next to a used figure. */
        public final List<String> extras;

        Field(String id, String label, String... metrics) {
            this(id, label, List.of(), metrics);
        }

        Field(String id, String label, List<String> extras, String... metrics) {
            this.id = id;
            this.label = label;
            this.metrics = List.of(metrics);
            this.extras = extras;
        }
    }

    /** Every field, in the order the strip draws them. */
    public static final List<Field> ALL = List.of(
            new Field("fps", "FPS", "fps.current"),
            new Field("fps.low1", "1% low", "fps.low1"),
            new Field("frametime", "Frame time", "frametime.average"),
            new Field("cpu.load", "CPU", "cpu.load.total"),
            new Field("cpu.temp", "CPU temp", "cpu.temp"),
            new Field("gpu.load", "GPU", "gpu.load"),
            new Field("gpu.temp", "GPU temp", "gpu.temp"),
            new Field("gpu.vram", "VRAM", List.of("gpu.mem.total"), "gpu.mem.used"),
            new Field("gpu.clock", "GPU clock", "gpu.clock"),
            new Field("gpu.power", "GPU power", "gpu.power"),
            new Field("ram", "RAM", List.of("ram.total"), "ram.used"),
            new Field("net", "NET", List.of("net.tx"), "net.rx"));

    /** Saved selections the settings page offers as one click. They are only lists of the fields above. */
    public static final Map<String, List<String>> PRESETS = presets();

    private static Map<String, List<String>> presets() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("FPS only", List.of("fps"));
        m.put("FPS + usage + temperature", List.of("fps", "cpu.load", "gpu.load", "cpu.temp", "gpu.temp"));
        m.put("Everything", ids(ALL));
        return m;
    }

    private static List<String> ids(List<Field> fields) {
        List<String> out = new ArrayList<>();
        for (Field f : fields) out.add(f.id);
        return out;
    }

    public static Field byId(String id) {
        for (Field f : ALL) if (f.id.equals(id)) return f;
        return null;
    }

    /**
     * Reads the saved list. The old overlay.rows names (cpu, ram, net, temp, fan, gpu, fps) are mapped to the closest
     * new field so a saved choice keeps working; "fan" has no field any more and is dropped; an unknown name is
     * dropped rather than guessed at. An empty result means nothing valid was saved, and the caller uses the default.
     */
    public static List<Field> parse(String saved) {
        List<String> wanted = new ArrayList<>();
        if (saved != null) {
            for (String raw : saved.split(",")) {
                String id = raw.trim();
                switch (id) {
                    case "cpu": id = "cpu.load"; break;
                    case "temp": id = "cpu.temp"; break;
                    case "gpu": id = "gpu.load"; break;
                    default: break;
                }
                if (!id.isEmpty() && !wanted.contains(id)) wanted.add(id);
            }
        }
        List<Field> out = new ArrayList<>();
        for (Field f : ALL) if (wanted.contains(f.id)) out.add(f);
        return out;
    }

    /** The default when nothing valid is saved: frame rate and the two usage figures. */
    public static List<Field> defaults() {
        List<Field> out = new ArrayList<>();
        for (String id : List.of("fps", "cpu.load", "gpu.load")) out.add(byId(id));
        return out;
    }

    /** Which metric ids a set of fields needs, so a caller can see what it is asking for. */
    public static List<String> metricsFor(List<Field> fields) {
        List<String> out = new ArrayList<>();
        for (Field f : fields) {
            for (String m : f.metrics) if (!out.contains(m)) out.add(m);
            for (String m : f.extras) if (!out.contains(m)) out.add(m);
        }
        return out;
    }

    /**
     * The widest a strip line gets, in characters. This is the width the strip already had when it cut reasons at 60
     * characters, so a long reason now wraps inside the same strip instead of making it wider than the user sees.
     */
    public static final int LINE_CHARS = 60;

    /**
     * The text of one line, whole. Measured: label and figure. Otherwise: label, the state word and the full reason.
     *
     * <p>Nothing is cut here. A reason that stopped at 60 characters and an ellipsis read as a broken sentence inside
     * an unclosed bracket, which is worse than a long line: the reader cannot tell what the machine said. The strip
     * wraps this text with {@link #wrap(String, int)} instead.
     */
    public static String line(Field f, List<Reading> readings) {
        Reading found = null;
        for (String metric : f.metrics) {
            for (Reading r : readings) {
                if (!r.metric.equals(metric)) continue;
                if (r.measured) return label(f) + "  " + format(f, r, readings);
                if (found == null) found = r;
            }
        }
        if (found == null) return label(f) + "  UNAVAILABLE (no reading was returned)";
        return label(f) + "  " + found.stateLabel() + " (" + found.reason.trim() + ")";
    }

    /**
     * Breaks one line into the lines the strip draws, at spaces, inside the width the strip already has.
     *
     * <p>A word is never split and no ellipsis is ever added, so rejoining the result with single spaces gives the
     * line back exactly. A single word wider than the limit keeps its own line rather than being cut: it is the only
     * case where a drawn line is wider than the limit, and it is a real word the user can read.
     */
    public static List<String> wrap(String text, int maxChars) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isBlank()) return out;
        int limit = Math.max(1, maxChars);
        StringBuilder cur = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            if (cur.length() == 0) {
                cur.append(word);
            } else if (cur.length() + 1 + word.length() <= limit) {
                cur.append(' ').append(word);
            } else {
                out.add(cur.toString());
                cur.setLength(0);
                cur.append(word);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    private static String label(Field f) { return f.label; }

    private static String format(Field f, Reading r, List<Reading> all) {
        if (f.id.equals("ram") || f.id.equals("gpu.vram")) {
            String totalId = f.id.equals("ram") ? "ram.total" : "gpu.mem.total";
            for (Reading t : all) {
                if (t.metric.equals(totalId) && t.measured) return r.display() + " / " + t.display();
            }
        }
        if (f.id.equals("net")) {
            for (Reading t : all) {
                if (t.metric.equals("net.tx") && t.measured) return r.display() + " / " + t.display();
            }
        }
        return r.display();
    }

}
