package com.dsx.launcher;

import java.util.LinkedHashMap;
import java.util.Map;

/** One entry the launcher can start: an application, a shortcut, or a bundle, as the system describes it. */
public final class AppEntry {
    public final String name;
    /** The command line as the system records it, with the field codes removed. Empty for a file the desktop opens. */
    public final String exec;
    /** A path the desktop should open, for shortcuts and bundles. Empty when the entry is a command. */
    public final String path;
    public final String icon;
    public final String comment;
    public final String categories;
    public final String source;

    public AppEntry(String name, String exec, String path, String icon, String comment, String categories, String source) {
        this.name = name == null ? "" : name;
        this.exec = exec == null ? "" : exec;
        this.path = path == null ? "" : path;
        this.icon = icon == null ? "" : icon;
        this.comment = comment == null ? "" : comment;
        this.categories = categories == null ? "" : categories;
        this.source = source == null ? "" : source;
    }

    /** A stable key for favourites: the command when there is one, otherwise the path. */
    public String key() { return !exec.isEmpty() ? "cmd:" + exec : "path:" + path; }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("exec", exec);
        m.put("path", path);
        m.put("icon", icon);
        m.put("source", source);
        return m;
    }

    @Override public String toString() { return name; }
}
