package com.dsx.core;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** JSON-backed settings store with dotted paths and atomic saves. */
public final class Settings {
    private final Path file;
    private Map<String, Object> root = new LinkedHashMap<>();
    private boolean dirty;

    public Settings(Path file) { this.file = file; }

    public synchronized void load() {
        try {
            if (Files.exists(file)) {
                String txt = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                root = Json.parseObject(txt);
                normaliseDottedKeys();
                Log.info("settings loaded from " + file);
            } else {
                root = defaults();
                save();
                Log.info("settings created with defaults at " + file);
            }
        } catch (Exception e) {
            Log.error("settings load failed, using defaults", e);
            root = defaults();
        }
    }

    private Map<String, Object> defaults() {
        Map<String, Object> m = new LinkedHashMap<>();
        // A key with a dot in it is a path, not a name: every default goes in through set() so get() can find it again.
        // These six were written as literal keys beside a nested "ui" object, so they were never read, and the file held
        // two shapes at once: exactly the kind of thing that later makes one part of the app write where another reads.
        set("ui.theme", "stealth-black");
        set("ui.reduceEffects", false);
        set("ui.startView", "dashboard");
        set("ui.dashboardOrder", new ArrayList<Object>(Arrays.asList("cpu", "gpu", "ram", "storage", "network", "temp", "theme", "profile", "gaming")));
        set("ui.dashboardHidden", new ArrayList<Object>());
        set("ui.safeMode", false);
        set("app.firstRunDone", false);
        set("app.cleanExit", false);
        set("metrics.intervalMs", 1000);
        set("ui.hideTaskbar", false);
        set("desktop.wallpaper.enabled", false);
        set("desktop.wallpaper.rotation.enabled", false);
        set("desktop.wallpaper.rotation.minutes", 30);
        set("desktop.widgets", new ArrayList<Object>());
        set("gaming.mode", false);
        set("gaming.autoDetect", false);
        set("gaming.whitelist", new ArrayList<Object>());
        set("gaming.profiles", new LinkedHashMap<String, Object>());
        set("automation.rules", new ArrayList<Object>());
        set("plugins.enabled", new ArrayList<Object>());
        set("plugins.approved", new ArrayList<Object>());
        return m;
    }

    @SuppressWarnings("unchecked")
    public synchronized Object get(String path, Object def) {
        String[] parts = path.split("\\.");
        Object cur = root;
        for (String p : parts) {
            if (!(cur instanceof Map)) { cur = null; break; }
            cur = ((Map<String, Object>) cur).get(p);
            if (cur == null) break;
        }
        if (cur != null) return cur;
        // A file written by an older build can hold the whole path as one literal key ("ui.theme"); it means the same
        // thing, so it is read rather than ignored until the next save moves it into the tree.
        Object flat = root.get(path);
        return flat == null ? def : flat;
    }

    /**
     * Moves any key written with dots in its name into the tree, so a file has one shape.
     *
     * The defaults used to be written as literal keys ("ui.theme", "ui.safeMode"), which get() reads as a path and
     * therefore never saw, sitting in the same file beside a nested "ui" object written by set(). The tree wins where
     * both exist; the flat key is dropped either way, so the next save writes one shape only.
     */
    private void normaliseDottedKeys() {
        java.util.List<String> flat = new ArrayList<>();
        for (String k : new ArrayList<>(root.keySet())) if (k.indexOf('.') > 0) flat.add(k);
        if (flat.isEmpty()) return;
        for (String k : flat) {
            Object v = root.remove(k);
            if (get(k, null) == null) set(k, v);
        }
        dirty = true;
        Log.info("settings: " + flat.size() + " key(s) were written with dots in their name and were moved into the tree");
    }

    public String getString(String path, String def) { Object o = get(path, def); if (o == null || o instanceof Map || o instanceof List) return def; return String.valueOf(o); }
    public boolean getBool(String path, boolean def) { Object o = get(path, null); if (o instanceof Boolean) return (Boolean) o; if (o instanceof String) return Boolean.parseBoolean((String) o); return def; }
    public int getInt(String path, int def) { Object o = get(path, null); return o instanceof Number ? ((Number) o).intValue() : def; }
    public double getDouble(String path, double def) { Object o = get(path, null); return o instanceof Number ? ((Number) o).doubleValue() : def; }

    @SuppressWarnings("unchecked")
    public synchronized List<Object> getList(String path) {
        Object o = get(path, null);
        return o instanceof List ? (List<Object>) o : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public synchronized Map<String, Object> getMap(String path) {
        Object o = get(path, null);
        return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public synchronized void set(String path, Object value) {
        String[] parts = path.split("\\.");
        Map<String, Object> cur = root;
        for (int i = 0; i < parts.length - 1; i++) {
            Object next = cur.get(parts[i]);
            if (!(next instanceof Map)) { next = new LinkedHashMap<String, Object>(); cur.put(parts[i], next); }
            cur = (Map<String, Object>) next;
        }
        cur.put(parts[parts.length - 1], value);
        dirty = true;
    }

    @SuppressWarnings("unchecked")
    public synchronized void remove(String path) {
        String[] parts = path.split("\\.");
        Map<String, Object> cur = root;
        for (int i = 0; i < parts.length - 1; i++) {
            Object next = cur.get(parts[i]);
            if (!(next instanceof Map)) return;
            cur = (Map<String, Object>) next;
        }
        cur.remove(parts[parts.length - 1]);
        dirty = true;
    }

    public synchronized Map<String, Object> raw() { return root; }

    public synchronized boolean isDirty() { return dirty; }

    public synchronized void save() {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, Json.write(root).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (Exception e) {
            Log.error("settings save failed", e);
        }
    }

    public Path file() { return file; }
}
