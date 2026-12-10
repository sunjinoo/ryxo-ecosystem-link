package com.dsx.hwmon;

import com.dsx.core.Json;
import com.dsx.core.Log;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The user's own monitoring setup on disk: alert rules and per-game overlay profiles.
 *
 * <p>It lives in one JSON file in the app's data folder rather than in the settings file, because it is a list that
 * grows and is edited as a whole, and a half-written list in the middle of the settings tree is the kind of thing
 * that costs a user their settings. A file that cannot be read is reported and replaced on the next save, never
 * silently ignored while the page shows defaults as if they were the user's.
 */
public final class MonitorStore {

    private final Path file;
    private final List<AlertRule> alerts = new ArrayList<>();
    private final List<GameMonitorProfile> profiles = new ArrayList<>();
    private String loadProblem = "";

    public MonitorStore(Path file) {
        this.file = file;
    }

    public Path file() { return file; }

    /** Why the file could not be read, empty when it could or when there was nothing to read. */
    public String loadProblem() { return loadProblem; }

    public void load() {
        alerts.clear();
        profiles.clear();
        loadProblem = "";
        if (!Files.exists(file)) {
            seedDefaults();
            save();
            return;
        }
        try {
            Map<String, Object> root = Json.parseObject(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            for (Object o : Json.list(root, "alerts")) {
                if (!(o instanceof Map)) continue;
                @SuppressWarnings("unchecked")
                Map<String, Object> m = (Map<String, Object>) o;
                AlertRule r = alertFrom(m);
                if (r != null) alerts.add(r);
            }
            for (Object o : Json.list(root, "profiles")) {
                if (!(o instanceof Map)) continue;
                @SuppressWarnings("unchecked")
                Map<String, Object> m = (Map<String, Object>) o;
                GameMonitorProfile p = GameMonitorProfile.fromMap(m);
                if (p != null) profiles.add(p);
            }
            Log.info("monitor setup loaded: " + alerts.size() + " alert rules, " + profiles.size() + " game profiles");
        } catch (Exception e) {
            loadProblem = "The monitoring setup could not be read (" + Log.describe(e) + "), so it starts empty.";
            Log.warn(loadProblem);
            seedDefaults();
        }
    }

    /** Two rules that are worth having before anyone configures anything, and that can be removed like any other. */
    private void seedDefaults() {
        alerts.add(new AlertRule("gpu.temp", AlertRule.Direction.ABOVE, 85, 5000, 120_000, true));
        alerts.add(new AlertRule("cpu.temp", AlertRule.Direction.ABOVE, 90, 5000, 120_000, true));
    }

    public void save() {
        try {
            Path parent = file.getParent();
            if (parent != null) Files.createDirectories(parent);
            Map<String, Object> root = new LinkedHashMap<>();
            List<Object> a = new ArrayList<>();
            for (AlertRule r : alerts) a.add(alertTo(r));
            List<Object> p = new ArrayList<>();
            for (GameMonitorProfile g : profiles) p.add(g.toMap());
            root.put("alerts", a);
            root.put("profiles", p);
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, Json.write(root).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Log.error("monitor setup could not be saved", e);
        }
    }

    private static Map<String, Object> alertTo(AlertRule r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("metric", r.metricId);
        m.put("direction", r.direction.name());
        m.put("threshold", r.threshold);
        m.put("sustainMs", r.sustainMs);
        m.put("cooldownMs", r.cooldownMs);
        m.put("enabled", r.enabled);
        return m;
    }

    private static AlertRule alertFrom(Map<String, Object> m) {
        Object metric = m.get("metric");
        if (metric == null || String.valueOf(metric).isBlank()) return null;
        AlertRule.Direction dir = "BELOW".equalsIgnoreCase(String.valueOf(m.get("direction")))
                ? AlertRule.Direction.BELOW : AlertRule.Direction.ABOVE;
        double threshold = m.get("threshold") instanceof Number n ? n.doubleValue() : 0;
        long sustain = m.get("sustainMs") instanceof Number n ? n.longValue() : 3000;
        long cooldown = m.get("cooldownMs") instanceof Number n ? n.longValue() : 60_000;
        boolean enabled = !Boolean.FALSE.equals(m.get("enabled"));
        return new AlertRule(String.valueOf(metric), dir, threshold, sustain, cooldown, enabled);
    }

    public List<AlertRule> alerts() { return new ArrayList<>(alerts); }

    public void setAlerts(List<AlertRule> next) {
        alerts.clear();
        if (next != null) for (AlertRule r : next) if (r != null) alerts.add(r);
        save();
    }

    public void addAlert(AlertRule r) {
        if (r == null) return;
        alerts.add(r);
        save();
    }

    public boolean removeAlert(AlertRule r) {
        boolean ok = alerts.remove(r);
        if (ok) save();
        return ok;
    }

    public List<GameMonitorProfile> profiles() { return new ArrayList<>(profiles); }

    /** The profile for a running process, or null when that game has none. */
    public GameMonitorProfile profileFor(String process) {
        for (GameMonitorProfile p : profiles) if (p.matches(process)) return p;
        return null;
    }

    public GameMonitorProfile profile(String exe) {
        String key = GameMonitorProfile.normalise(exe);
        for (GameMonitorProfile p : profiles) if (GameMonitorProfile.normalise(p.exe).equals(key)) return p;
        return null;
    }

    /** Adds a profile, or replaces the one with the same executable. */
    public void put(GameMonitorProfile p) {
        if (p == null) return;
        String key = GameMonitorProfile.normalise(p.exe);
        profiles.removeIf(existing -> GameMonitorProfile.normalise(existing.exe).equals(key));
        profiles.add(p);
        save();
    }

    public boolean removeProfile(String exe) {
        String key = GameMonitorProfile.normalise(exe);
        boolean ok = profiles.removeIf(p -> GameMonitorProfile.normalise(p.exe).equals(key));
        if (ok) save();
        return ok;
    }
}
