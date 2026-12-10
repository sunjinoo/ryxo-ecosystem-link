package com.dsx.hwmon;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the overlay shows while one particular game is running.
 *
 * <p>The overlay settings in the app are one set for everything. A game wants its own: a competitive shooter wants
 * frame rate and frame time in a corner and nothing else, a slow builder wants everything in a column. A profile is
 * matched by executable name, because that is the only thing that stays the same when a game is launched from a
 * different store or a different path, and the name is compared without case or a trailing ".exe" so a profile
 * written on one machine matches the same game on another.
 */
public final class GameMonitorProfile {

    /** Where the overlay sits, relative to the screen it is on. */
    public enum Anchor {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CUSTOM;

        public static Anchor parse(String s) {
            if (s == null) return CUSTOM;
            switch (s.trim().toUpperCase(Locale.ROOT)) {
                case "TOP_LEFT": return TOP_LEFT;
                case "TOP_RIGHT": return TOP_RIGHT;
                case "BOTTOM_LEFT": return BOTTOM_LEFT;
                case "BOTTOM_RIGHT": return BOTTOM_RIGHT;
                default: return CUSTOM;
            }
        }
    }

    public static final String DEFAULT_METRICS = "fps.current,fps.average,fps.low1,frametime.average,cpu.load.total,gpu.load,gpu.temp,ram.percent";

    public String exe;
    public String displayName;
    public boolean enabled = true;
    public List<String> metrics = new ArrayList<>();
    public Anchor anchor = Anchor.TOP_LEFT;
    public int offsetX = 24;
    public int offsetY = 24;
    public double scale = 1.0;
    public double opacity = 0.9;

    public GameMonitorProfile(String exe) {
        this.exe = normalise(exe);
        this.displayName = exe;
        this.metrics = new ArrayList<>(List.of(DEFAULT_METRICS.split(",")));
    }

    /** The key a running process is matched on: lower case, no folder, no ".exe". */
    public static String normalise(String process) {
        if (process == null) return "";
        String s = process.trim();
        int slash = Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\'));
        if (slash >= 0) s = s.substring(slash + 1);
        if (s.toLowerCase(Locale.ROOT).endsWith(".exe")) s = s.substring(0, s.length() - 4);
        return s.toLowerCase(Locale.ROOT);
    }

    public boolean matches(String process) {
        String n = normalise(process);
        return !n.isEmpty() && n.equals(normalise(exe));
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("exe", exe);
        m.put("name", displayName);
        m.put("enabled", enabled);
        m.put("metrics", new ArrayList<Object>(metrics));
        m.put("anchor", anchor.name());
        m.put("offsetX", offsetX);
        m.put("offsetY", offsetY);
        m.put("scale", scale);
        m.put("opacity", opacity);
        return m;
    }

    public static GameMonitorProfile fromMap(Map<String, Object> m) {
        if (m == null) return null;
        Object exe = m.get("exe");
        if (exe == null || String.valueOf(exe).isBlank()) return null;
        GameMonitorProfile p = new GameMonitorProfile(String.valueOf(exe));
        Object name = m.get("name");
        if (name != null) p.displayName = String.valueOf(name);
        p.enabled = !Boolean.FALSE.equals(m.get("enabled"));
        Object metrics = m.get("metrics");
        if (metrics instanceof List<?> list) {
            p.metrics = new ArrayList<>();
            for (Object o : list) if (o != null) p.metrics.add(String.valueOf(o));
        }
        p.anchor = Anchor.parse(String.valueOf(m.getOrDefault("anchor", "CUSTOM")));
        p.offsetX = intOf(m.get("offsetX"), 24);
        p.offsetY = intOf(m.get("offsetY"), 24);
        p.scale = clamp(doubleOf(m.get("scale"), 1.0), 0.7, 2.0);
        p.opacity = clamp(doubleOf(m.get("opacity"), 0.9), 0.25, 1.0);
        return p;
    }

    private static int intOf(Object o, int def) {
        return o instanceof Number n ? n.intValue() : def;
    }

    private static double doubleOf(Object o, double def) {
        return o instanceof Number n ? n.doubleValue() : def;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
