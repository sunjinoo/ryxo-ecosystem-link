package com.dsx.plugins;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;
import com.dsx.core.Log;
import com.dsx.core.Notifications;
import com.dsx.core.Settings;
import com.dsx.metrics.MetricsService;
import com.dsx.metrics.Snapshot;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Plugin host. A plugin is a folder in the plugins directory holding plugin.json and its jars.
 * Nothing is executed until the user has seen its declared permissions and approved it.
 */
public final class PluginManager {
    public static final class Installed {
        public final Path dir;
        public final String id;
        public final String name;
        public final String version;
        public final String description;
        public final String mainClass;
        public final List<String> permissions = new ArrayList<>();
        public final List<String> jars = new ArrayList<>();
        public boolean loaded;
        public PluginApi instance;
        public String error = "";

        Installed(Path dir, Map<String, Object> m) {
            this.dir = dir;
            this.id = Json.str(m, "id", dir.getFileName().toString());
            this.name = Json.str(m, "name", this.id);
            this.version = Json.str(m, "version", "0.0.0");
            this.description = Json.str(m, "description", "");
            this.mainClass = Json.str(m, "mainClass", "");
            for (Object o : Json.list(m, "permissions")) permissions.add(String.valueOf(o));
            for (Object o : Json.list(m, "jars")) jars.add(String.valueOf(o));
        }

        public boolean approved(Settings s) { return s.getList("plugins.approved").contains(id); }

        public boolean enabled(Settings s) { return s.getList("plugins.enabled").contains(id); }
    }

    private final Settings settings;
    private final MetricsService metrics;
    private final Notifications notifications;
    private final List<Installed> installed = new ArrayList<>();

    public PluginManager(Settings settings, MetricsService metrics, Notifications notifications) {
        this.settings = settings;
        this.metrics = metrics;
        this.notifications = notifications;
    }

    public List<Installed> installed() { return installed; }

    public Path pluginsDir() {
        Path p = AppPaths.plugins();
        try { Files.createDirectories(p); } catch (Exception ignored) { }
        return p;
    }

    public List<Installed> scan() {
        java.util.Map<String, Installed> previous = new java.util.HashMap<>();
        for (Installed p : installed) previous.put(p.id, p);
        installed.clear();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(pluginsDir())) {
            for (Path dir : ds) {
                if (!Files.isDirectory(dir)) continue;
                Path manifest = dir.resolve("plugin.json");
                if (!Files.exists(manifest)) continue;
                try {
                    Map<String, Object> m = Json.parseObject(new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8));
                    installed.add(new Installed(dir, m));
                } catch (Exception e) {
                    Log.warn("bad plugin manifest in " + dir.getFileName() + ": " + Log.describe(e));
                }
            }
        } catch (Exception e) {
            Log.error("plugin scan failed", e);
        }
        installed.sort(Comparator.comparing(a -> a.name.toLowerCase(Locale.ROOT)));
        // carry live state across rescans so an already running plugin keeps its instance and its panel
        for (Installed p : installed) {
            Installed old = previous.get(p.id);
            if (old != null && old.loaded && old.instance != null) {
                p.instance = old.instance;
                p.loaded = true;
                p.error = old.error;
            }
        }
        return installed;
    }

    public void approve(Installed p) {
        List<Object> approved = new ArrayList<>(settings.getList("plugins.approved"));
        if (!approved.contains(p.id)) approved.add(p.id);
        settings.set("plugins.approved", approved);
        settings.save();
        Log.info("plugin approved: " + p.id + " permissions=" + p.permissions);
    }

    public void setEnabled(Installed p, boolean on) {
        List<Object> enabled = new ArrayList<>(settings.getList("plugins.enabled"));
        enabled.remove(p.id);
        if (on) enabled.add(p.id);
        settings.set("plugins.enabled", enabled);
        settings.save();
        if (on) load(p); else unload(p);
    }

    public boolean load(Installed p) {
        if (!p.approved(settings)) {
            p.error = "not approved by the user yet";
            return false;
        }
        if (settings.getBool("ui.safeMode", false)) {
            p.error = "safe mode is on, plugins stay off";
            return false;
        }
        try {
            List<URL> urls = new ArrayList<>();
            urls.add(p.dir.toUri().toURL());
            for (String jar : p.jars) {
                Path j = p.dir.resolve(jar);
                if (!Files.exists(j)) {
                    p.error = "missing jar: " + jar;
                    return false;
                }
                urls.add(j.toUri().toURL());
            }
            URLClassLoader cl = new URLClassLoader(urls.toArray(new URL[0]), getClass().getClassLoader());
            Class<?> c = Class.forName(p.mainClass, true, cl);
            Object o = c.getDeclaredConstructor().newInstance();
            if (!(o instanceof PluginApi)) {
                p.error = p.mainClass + " does not implement PluginApi";
                return false;
            }
            PluginApi api = (PluginApi) o;
            api.init(new Ctx(p));
            p.instance = api;
            p.loaded = true;
            p.error = "";
            Log.info("plugin loaded: " + p.id + " " + p.version);
            return true;
        } catch (Throwable t) {
            p.error = Log.describe(t);
            Log.error("plugin load failed: " + p.id, t);
            return false;
        }
    }

    public void unload(Installed p) {
        try {
            if (p.instance != null) p.instance.dispose();
        } catch (Exception e) {
            Log.warn("plugin dispose failed: " + Log.describe(e));
        }
        p.instance = null;
        p.loaded = false;
        Log.info("plugin unloaded: " + p.id);
    }

    public void loadEnabled() {
        for (Installed p : installed) {
            if (p.enabled(settings) && p.approved(settings)) load(p);
        }
    }

    public void remove(Installed p) {
        unload(p);
        try {
            Files.walk(p.dir)
                    .sorted(Comparator.reverseOrder())
                    .forEach(f -> { try { Files.deleteIfExists(f); } catch (Exception ignored) { } });
            installed.remove(p);
            List<Object> enabled = new ArrayList<>(settings.getList("plugins.enabled"));
            enabled.remove(p.id);
            settings.set("plugins.enabled", enabled);
            List<Object> approved = new ArrayList<>(settings.getList("plugins.approved"));
            approved.remove(p.id);
            settings.set("plugins.approved", approved);
            settings.save();
            Log.info("plugin removed: " + p.id);
        } catch (Exception e) {
            Log.error("plugin remove failed", e);
        }
    }

    private final class Ctx implements PluginApi.PluginContext {
        private final Installed p;
        Ctx(Installed p) { this.p = p; }

        @Override public String getSetting(String key, String def) { return settings.getString("plugins.data." + p.id + "." + key, def); }

        @Override public void setSetting(String key, String value) {
            settings.set("plugins.data." + p.id + "." + key, value);
            settings.save();
        }

        @Override public Snapshot latestMetrics() { return metrics.latest(); }

        @Override public void notify(String title, String text) { notifications.info(title, text); }

        @Override public String pluginDataDir() {
            Path d = p.dir.resolve("data");
            try { Files.createDirectories(d); } catch (Exception ignored) { }
            return d.toString();
        }
    }
}
