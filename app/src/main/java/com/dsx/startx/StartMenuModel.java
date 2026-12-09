package com.dsx.startx;

import com.dsx.launcher.AppEntry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Start menu's state: which applications it shows, in which order, and where the keyboard is.
 *
 * <p>It holds no window, so the ordering, the filtering and the keyboard walk are checked without one. The order is
 * the one a person expects: what they pinned, then what they started recently, then everything else. A search
 * replaces all three with one flat result list, because a search that still splits into sections buries the match.
 */
public final class StartMenuModel {

    /** One row of the menu. {@code section} is set on the row that starts a group, so the view draws one header. */
    public static final class Row {
        public final AppEntry entry;
        public final String section;

        Row(AppEntry entry, String section) { this.entry = entry; this.section = section; }

        public String name() { return entry.name; }
        public String detail() { return entry.exec.isEmpty() ? entry.path : entry.exec; }
    }

    private final List<AppEntry> all = new ArrayList<>();
    private final List<String> pinned = new ArrayList<>();
    private final List<String> recents = new ArrayList<>();
    private final Map<String, List<String>> groups = new LinkedHashMap<>();
    private String query = "";
    private int selection;

    /** Replaces the application list and the state that orders it. */
    public void update(List<AppEntry> applications, List<String> pinKeys, List<String> recentKeys,
                       Map<String, List<String>> groupMap) {
        all.clear();
        if (applications != null) all.addAll(applications);
        pinned.clear();
        if (pinKeys != null) pinned.addAll(pinKeys);
        recents.clear();
        if (recentKeys != null) recents.addAll(recentKeys);
        groups.clear();
        if (groupMap != null) groups.putAll(groupMap);
        clampSelection();
    }

    public void setQuery(String q) {
        query = q == null ? "" : q.trim();
        selection = 0;
    }

    public String query() { return query; }

    public boolean searching() { return !query.isBlank(); }

    /** The rows the menu shows right now, in order, with a section label on the first row of each group. */
    public List<Row> rows() {
        List<Row> out = new ArrayList<>();
        if (all.isEmpty()) return out;
        if (searching()) {
            for (AppEntry e : matches(all)) out.add(new Row(e, ""));
            return out;
        }
        List<AppEntry> pinRows = byKeys(pinned);
        // a group is drawn as its own section, so a pinned entry that belongs to one is not repeated in the pins
        List<String> grouped = new ArrayList<>();
        for (List<String> keys : groups.values()) grouped.addAll(keys);
        List<AppEntry> loosePins = new ArrayList<>();
        for (AppEntry e : pinRows) if (!grouped.contains(e.key())) loosePins.add(e);
        addSection(out, "Pinned", loosePins);

        for (Map.Entry<String, List<String>> g : groups.entrySet()) {
            addSection(out, g.getKey(), byKeys(g.getValue()));
        }

        List<AppEntry> recentRows = new ArrayList<>();
        for (AppEntry e : byKeys(recents)) {
            if (contains(pinRows, e.key())) continue;
            boolean inGroup = false;
            for (List<String> keys : groups.values()) if (keys.contains(e.key())) inGroup = true;
            if (!inGroup) recentRows.add(e);
        }
        addSection(out, "Recent", recentRows);

        List<AppEntry> rest = new ArrayList<>();
        for (AppEntry e : all) {
            if (contains(pinRows, e.key()) || contains(recentRows, e.key())) continue;
            boolean inGroup = false;
            for (List<String> keys : groups.values()) if (keys.contains(e.key())) inGroup = true;
            if (!inGroup) rest.add(e);
        }
        addSection(out, "All applications", rest);
        return out;
    }

    /** How many rows the menu has, which is what the keyboard moves through. */
    public int size() { return rows().size(); }

    public int selection() { return clampSelection(); }

    public void setSelection(int index) { selection = index; clampSelection(); }

    /** Moves the selection, wrapping at both ends: what the arrow keys do. */
    public void move(int delta) {
        int n = size();
        if (n == 0) { selection = 0; return; }
        selection = StartX.move(clampSelection(), delta, n);
    }

    /** The row the keyboard is on, or null when the menu has nothing to offer. */
    public Row selected() {
        List<Row> rows = rows();
        int i = clampSelection();
        return rows.isEmpty() || i < 0 || i >= rows.size() ? null : rows.get(i);
    }

    /** The number of applications behind the menu, before any filtering. */
    public int total() { return all.size(); }

    // ------------------------------------------------------------------ internals

    private int clampSelection() {
        int n = size();
        if (n == 0) { selection = 0; return 0; }
        if (selection < 0) selection = 0;
        if (selection >= n) selection = n - 1;
        return selection;
    }

    private void addSection(List<Row> out, String section, List<AppEntry> entries) {
        if (entries.isEmpty()) return;
        boolean first = true;
        for (AppEntry e : entries) {
            out.add(new Row(e, first ? section : ""));
            first = false;
        }
    }

    private List<AppEntry> byKeys(List<String> keys) {
        List<AppEntry> out = new ArrayList<>();
        for (String k : keys) {
            for (AppEntry e : all) {
                if (e.key().equals(k) && !contains(out, k)) { out.add(e); break; }
            }
        }
        return out;
    }

    private static boolean contains(List<AppEntry> list, String key) {
        for (AppEntry e : list) if (e.key().equals(key)) return true;
        return false;
    }

    /** Name first, then the command, then the comment: a search for "fire" finds Firefox without opening a file. */
    private List<AppEntry> matches(List<AppEntry> entries) {
        List<AppEntry> out = new ArrayList<>();
        for (AppEntry e : entries) if (matchesQuery(e)) out.add(e);
        return out;
    }

    private boolean matchesQuery(AppEntry e) {
        String q = query.toLowerCase(Locale.ROOT);
        return e.name.toLowerCase(Locale.ROOT).contains(q)
                || e.exec.toLowerCase(Locale.ROOT).contains(q)
                || e.comment.toLowerCase(Locale.ROOT).contains(q);
    }
}
