package com.dsx.display;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every screen the machine has, each with its own wallpaper, layout and theme.
 *
 * <p>The model is deliberately separate from the window toolkit: the app supplies what the screens are, this class
 * decides what each one gets, what happens when a screen is unplugged, and what happens when it comes back. Settings
 * are keyed by a stable screen id, so a monitor that is detached and reattached keeps the wallpaper, layout and theme
 * it had, and a screen that has never been seen is reported as unconfigured rather than silently given defaults.
 *
 * <p>What this cannot do is stated plainly rather than implied: Ryxo draws its own desktop surface on every screen,
 * so a different wallpaper per screen works inside Ryxo. The operating system's own wallpaper is a separate thing and
 * this class never claims to have changed it.
 */
public final class MonitorUniverse {

    /** A screen as the toolkit reports it, plus what the user has chosen for it. */
    public static final class Monitor {
        public final String id;
        public final String label;
        public final int x;
        public final int y;
        public final int width;
        public final int height;
        public final double scale;
        public final boolean primary;
        public String wallpaper = "";
        public String layout = "grid";
        public String theme = "";

        public Monitor(String id, String label, int x, int y, int width, int height, double scale, boolean primary) {
            this.id = id;
            this.label = label;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.scale = scale;
            this.primary = primary;
        }

        public int pixelWidth() { return (int) Math.round(width * scale); }
        public int pixelHeight() { return (int) Math.round(height * scale); }
        public boolean configured() { return !wallpaper.isEmpty() || !theme.isEmpty(); }
        public String size() { return width + "x" + height; }
        public String describe() {
            return label + " · " + size() + " · " + scale + "x" + (primary ? " · primary" : "");
        }
    }

    /** Where the screens come from. The app passes the toolkit; tests pass a list they can change. */
    public interface Screens {
        List<Monitor> detected();
    }

    /** What changed between the last look and this one. */
    public static final class Reconciliation {
        public final List<Monitor> active = new ArrayList<>();
        public final List<String> attached = new ArrayList<>();
        public final List<String> detached = new ArrayList<>();
        public final List<String> retained = new ArrayList<>();
        public final List<String> unconfigured = new ArrayList<>();

        public int count() { return active.size(); }

        public String summary() {
            StringBuilder b = new StringBuilder(active.size() + (active.size() == 1 ? " screen" : " screens"));
            if (!attached.isEmpty()) b.append(" · ").append(attached.size()).append(" new");
            if (!detached.isEmpty()) b.append(" · ").append(detached.size()).append(" detached");
            if (!retained.isEmpty()) b.append(" · ").append(retained.size()).append(" kept their settings");
            return b.toString();
        }
    }

    private final Screens screens;
    private final Map<String, Monitor> saved = new LinkedHashMap<>();
    private final Set<String> known = new LinkedHashSet<>();
    private Reconciliation last = new Reconciliation();

    public MonitorUniverse(Screens screens) {
        this.screens = screens;
    }

    /** Look at the screens again, restore settings by id, and report what moved. */
    public Reconciliation reconcile() {
        List<Monitor> detected = screens.detected();
        Reconciliation r = new Reconciliation();
        Set<String> seen = new LinkedHashSet<>();
        for (Monitor d : detected) {
            if (d == null || d.id == null || d.id.isEmpty()) continue;
            if (!seen.add(d.id)) continue;
            Monitor s = saved.get(d.id);
            if (s != null) {
                d.wallpaper = s.wallpaper;
                d.layout = s.layout;
                d.theme = s.theme;
                r.retained.add(d.id);
            }
            if (!known.contains(d.id)) r.attached.add(d.id);
            if (!d.configured()) r.unconfigured.add(d.id);
            r.active.add(d);
            saved.put(d.id, d);
        }
        for (String id : known) if (!seen.contains(id)) r.detached.add(id);
        known.clear();
        known.addAll(seen);
        last = r;
        return r;
    }

    public Reconciliation last() { return last; }

    public List<Monitor> active() { return new ArrayList<>(last.active); }

    public Monitor byId(String id) {
        for (Monitor m : last.active) if (m.id.equals(id)) return m;
        return null;
    }

    /** Screens that are saved but not currently plugged in. Their settings are kept, not discarded. */
    public List<Monitor> offline() {
        Set<String> live = new LinkedHashSet<>();
        for (Monitor m : last.active) live.add(m.id);
        List<Monitor> out = new ArrayList<>();
        for (Map.Entry<String, Monitor> e : saved.entrySet()) if (!live.contains(e.getKey())) out.add(e.getValue());
        return out;
    }

    public boolean setWallpaper(String id, String path) { return edit(id, m -> m.wallpaper = path == null ? "" : path); }

    public boolean setLayout(String id, String layout) {
        if (layout == null || layout.isBlank()) return false;
        return edit(id, m -> m.layout = layout);
    }

    public boolean setTheme(String id, String theme) { return edit(id, m -> m.theme = theme == null ? "" : theme); }

    private boolean edit(String id, java.util.function.Consumer<Monitor> change) {
        Monitor m = saved.get(id);
        if (m == null) return false;
        change.accept(m);
        return true;
    }

    /** Every screen the same, for the case where the user wants one desktop rather than several. */
    public int applyToAll(String wallpaper, String layout, String theme) {
        int n = 0;
        for (Monitor m : last.active) {
            if (wallpaper != null) m.wallpaper = wallpaper;
            if (layout != null && !layout.isBlank()) m.layout = layout;
            if (theme != null) m.theme = theme;
            n++;
        }
        return n;
    }

    /**
     * What the app can and cannot promise about wallpapers, in words the interface can show as-is.
     *
     * @param os the operating system name, as the platform reports it
     */
    public static String wallpaperStatement(String os) {
        String name = os == null || os.isBlank() ? "this system" : os;
        return com.dsx.i18n.T.fmt("Ryxo draws its own desktop on every screen, so each screen can carry a different "
                + "wallpaper, layout and theme. The operating system's own wallpaper on {0} is a separate setting and "
                + "Ryxo does not change it.", name);
    }

    // ---- stored settings -------------------------------------------------------------------------------------

    private static final String HEADER = "ryxo-monitors 1";

    public void save(Path file) throws IOException {
        StringBuilder b = new StringBuilder(HEADER).append('\n');
        for (Monitor m : saved.values()) {
            b.append(clean(m.id)).append('\t')
             .append(m.x).append('\t').append(m.y).append('\t')
             .append(m.width).append('\t').append(m.height).append('\t')
             .append(m.scale).append('\t').append(m.primary ? 1 : 0).append('\t')
             .append(clean(m.label)).append('\t')
             .append(clean(m.wallpaper)).append('\t')
             .append(clean(m.layout)).append('\t')
             .append(clean(m.theme)).append('\n');
        }
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        Files.write(file, b.toString().getBytes(StandardCharsets.UTF_8));
    }

    public void load(Path file) throws IOException {
        if (!Files.isRegularFile(file)) return;
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) continue;
            if (i == 0 && line.startsWith("ryxo-monitors")) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 11) continue;
            try {
                Monitor m = new Monitor(f[0], f[7], Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                        Integer.parseInt(f[3]), Integer.parseInt(f[4]), Double.parseDouble(f[5]), "1".equals(f[6]));
                m.wallpaper = f[8];
                m.layout = f[9].isEmpty() ? "grid" : f[9];
                m.theme = f[10];
                saved.put(m.id, m);
            } catch (NumberFormatException ignored) {
                // a damaged row is skipped rather than allowed to take the other screens down with it
            }
        }
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }
}
