package com.dsx.startx;

import com.dsx.core.Settings;
import com.dsx.launcher.AppEntry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The state behind Start X: what is pinned, how the pins are grouped, what was started recently, and how the keyboard
 * walks the list. It holds no window, so all of it can be tested without one.
 *
 * <p>Everything lives in the settings file, which means a pinned application survives a restart and is carried by the
 * same export and restore path as the rest of the configuration.
 */
public final class StartX {

    public static final int RECENT_LIMIT = 10;

    private final Settings settings;

    public StartX(Settings settings) {
        this.settings = settings;
    }

    // ---------------------------------------------------------------- pins

    /** Pinned entries, in the order the person put them. Each is key + name. */
    public List<String[]> pins() {
        List<String[]> out = new ArrayList<>();
        for (Object o : settings.getList("startx.pins")) {
            String line = String.valueOf(o);
            int sep = line.indexOf('\u0001');
            if (sep < 0) continue;
            out.add(new String[]{line.substring(0, sep), line.substring(sep + 1)});
        }
        return out;
    }

    public boolean isPinned(String key) {
        for (String[] p : pins()) if (p[0].equals(key)) return true;
        return false;
    }

    /** Pins an application. Pinning twice changes nothing, so the order stays stable. */
    public void pin(AppEntry e) {
        if (e == null || isPinned(e.key())) return;
        List<Object> list = new ArrayList<>(settings.getList("startx.pins"));
        list.add(e.key() + '\u0001' + e.name);
        settings.set("startx.pins", list);
        settings.save();
    }

    public void unpin(String key) {
        List<Object> list = new ArrayList<>(settings.getList("startx.pins"));
        list.removeIf(o -> String.valueOf(o).startsWith(key + '\u0001'));
        settings.set("startx.pins", list);
        // a pin that no longer exists cannot stay in a group either
        for (String g : groups().keySet()) removeFromGroup(g, key);
        settings.save();
    }

    // ---------------------------------------------------------------- groups

    /** Group name to the keys it holds. */
    public Map<String, List<String>> groups() {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : settings.getMap("startx.groups").entrySet()) {
            List<String> keys = new ArrayList<>();
            if (e.getValue() instanceof List<?> l) for (Object o : l) keys.add(String.valueOf(o));
            out.put(e.getKey(), keys);
        }
        return out;
    }

    public void createGroup(String name) {
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty() || groups().containsKey(clean)) return;
        Map<String, Object> g = new LinkedHashMap<>(settings.getMap("startx.groups"));
        g.put(clean, new ArrayList<String>());
        settings.set("startx.groups", g);
        settings.save();
    }

    public void removeGroup(String name) {
        Map<String, Object> g = new LinkedHashMap<>(settings.getMap("startx.groups"));
        g.remove(name);
        settings.set("startx.groups", g);
        settings.save();
    }

    /** Puts a pinned application in a group. Only pinned entries can be grouped, so a group cannot outlive its pin. */
    public boolean addToGroup(String group, String key) {
        if (!isPinned(key)) return false;
        Map<String, Object> g = new LinkedHashMap<>(settings.getMap("startx.groups"));
        if (!g.containsKey(group)) return false;
        List<Object> keys = new ArrayList<>();
        Object cur = g.get(group);
        if (cur instanceof List<?> l) keys.addAll(l);
        if (keys.contains(key)) return true;
        keys.add(key);
        g.put(group, keys);
        settings.set("startx.groups", g);
        settings.save();
        return true;
    }

    public void removeFromGroup(String group, String key) {
        Map<String, Object> g = new LinkedHashMap<>(settings.getMap("startx.groups"));
        Object cur = g.get(group);
        if (!(cur instanceof List<?> l)) return;
        List<Object> keys = new ArrayList<>(l);
        keys.remove(key);
        g.put(group, keys);
        settings.set("startx.groups", g);
        settings.save();
    }

    // ---------------------------------------------------------------- recents

    public List<String> recents() {
        List<String> out = new ArrayList<>();
        for (Object o : settings.getList("startx.recents")) out.add(String.valueOf(o));
        return out;
    }

    /** Records a launch: newest first, no duplicates, capped. */
    public void recordLaunch(String key) {
        if (key == null || key.isBlank()) return;
        List<Object> list = new ArrayList<>();
        list.add(key);
        for (String k : recents()) {
            if (k.equals(key) || list.size() >= RECENT_LIMIT) continue;
            list.add(k);
        }
        settings.set("startx.recents", list);
        settings.save();
    }

    // ---------------------------------------------------------------- layout and keyboard

    public boolean gridLayout() { return "grid".equals(settings.getString("startx.layout", "grid")); }

    public void setGridLayout(boolean grid) {
        settings.set("startx.layout", grid ? "grid" : "list");
        settings.save();
    }

    /** Moves a selection with wrapping, which is what the arrow keys do at the ends of a list. */
    public static int move(int index, int delta, int size) {
        if (size <= 0) return -1;
        int next = index + delta;
        if (next < 0) return size - 1;
        if (next >= size) return 0;
        return next;
    }
}
