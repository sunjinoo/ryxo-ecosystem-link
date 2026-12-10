package com.dsx.support;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;
import com.dsx.core.Log;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The clipboard history: what was copied, newest first, kept on disk so it survives a restart.
 *
 * Rules that the rest of the application relies on:
 *  - blank text is never stored;
 *  - copying the same text twice does not create a second entry, it moves the existing one to the top;
 *  - pinned entries are never dropped by the size cap;
 *  - a file that cannot be read starts an empty history and says so in the log instead of failing the app.
 *
 * No window, no toolkit: everything here can be checked from a terminal.
 */
public final class ClipboardStore {

    public static final int DEFAULT_MAX = 200;

    /** One copied item. Identity is the object, not an index, so a view can hold it across a rebuild. */
    public static final class Entry {
        public final String text;
        public boolean pinned;
        public long at;

        public Entry(String text, long at) { this.text = text; this.at = at; }

        public String preview() {
            String flat = text.replace('\r', ' ').replace('\n', ' ').trim();
            return flat.length() <= 160 ? flat : flat.substring(0, 157) + "...";
        }

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("text", text);
            m.put("pinned", pinned);
            m.put("at", (double) at);
            return m;
        }

        public static Entry fromMap(Map<String, Object> m) {
            Entry e = new Entry(Json.str(m, "text", ""), (long) Json.dbl(m, "at", 0));
            e.pinned = Json.bool(m, "pinned", false);
            return e;
        }
    }

    private final Path file;
    private int max = DEFAULT_MAX;
    private final List<Entry> entries = new ArrayList<>();
    private final List<Runnable> listeners = new ArrayList<>();

    public ClipboardStore(Path file) { this.file = file; }

    /** The history the application uses. */
    public static ClipboardStore open() {
        ClipboardStore s = new ClipboardStore(AppPaths.root().resolve("clipboard.json"));
        s.load();
        return s;
    }

    public Path file() { return file; }

    public synchronized int max() { return max; }

    public synchronized void setMax(int value) {
        max = Math.max(10, value);
        trim();
        save();
    }

    public synchronized List<Entry> all() { return new ArrayList<>(entries); }

    public synchronized int size() { return entries.size(); }

    public synchronized int pinnedCount() {
        int n = 0;
        for (Entry e : entries) if (e.pinned) n++;
        return n;
    }

    /** Adds text from the system clipboard. Returns the stored entry, or null when there is nothing new to store. */
    public synchronized Entry add(String text) {
        if (text == null || text.isBlank()) return null;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (e.text.equals(text)) {
                entries.remove(i);
                e.at = System.currentTimeMillis();
                entries.add(0, e);
                save();
                notifyListeners();
                return e;
            }
        }
        Entry e = new Entry(text, System.currentTimeMillis());
        entries.add(0, e);
        trim();
        save();
        notifyListeners();
        return e;
    }

    public synchronized boolean togglePin(Entry e) {
        if (e == null) return false;
        e.pinned = !e.pinned;
        save();
        notifyListeners();
        return e.pinned;
    }

    public synchronized void remove(Entry e) {
        if (e == null) return;
        entries.remove(e);
        save();
        notifyListeners();
    }

    /** Clears everything that is not pinned. Pinned items stay, because the user asked for them to stay. */
    public synchronized int clearUnpinned() {
        int before = entries.size();
        entries.removeIf(x -> !x.pinned);
        int removed = before - entries.size();
        if (removed > 0) { save(); notifyListeners(); }
        return removed;
    }

    /** Case-insensitive search over the stored text. An empty query returns everything. */
    public synchronized List<Entry> search(String query) {
        if (query == null || query.isBlank()) return all();
        String q = query.toLowerCase();
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries) if (e.text.toLowerCase().contains(q)) out.add(e);
        return out;
    }

    public void onChange(Runnable r) { listeners.add(r); }

    private void notifyListeners() {
        for (Runnable r : listeners) {
            try { r.run(); } catch (Exception e) { Log.warn("clipboard listener failed: " + Log.describe(e)); }
        }
    }

    private void trim() {
        for (int i = entries.size() - 1; i >= 0 && entries.size() > max; i--) {
            if (!entries.get(i).pinned) entries.remove(i);
        }
    }

    public synchronized void load() {
        entries.clear();
        if (file == null || !Files.isRegularFile(file)) return;
        try {
            Map<String, Object> root = Json.parseObject(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            max = Math.max(10, Json.i(root, "max", DEFAULT_MAX));
            for (Object o : Json.list(root, "entries")) {
                if (!(o instanceof Map)) continue;
                @SuppressWarnings("unchecked")
                Entry e = Entry.fromMap((Map<String, Object>) o);
                if (e.text != null && !e.text.isBlank()) entries.add(e);
            }
            trim();
        } catch (Exception e) {
            entries.clear();
            Log.warn("clipboard history unreadable at " + file + " - starting empty: " + Log.describe(e));
        }
    }

    public synchronized void save() {
        if (file == null) return;
        try {
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("max", (double) max);
            List<Object> list = new ArrayList<>();
            for (Entry e : entries) list.add(e.toMap());
            root.put("entries", list);
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, Json.write(root).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Log.error("clipboard history write failed", e);
        }
    }
}
