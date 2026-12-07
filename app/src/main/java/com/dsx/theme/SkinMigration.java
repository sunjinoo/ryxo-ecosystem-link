package com.dsx.theme;

import com.dsx.core.Log;
import com.dsx.core.Settings;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Moves a settings file written before the split onto the two independent keys.
 *
 * The rule this class exists to keep: nothing the user chose is reset or replaced without being named.
 * The desktop keeps exactly the theme it had; the interface gets a skin, and the fact that it was chosen
 * for the user is recorded in the returned note so the window can say it once.
 *
 * Pure enough to check from a terminal: {@link #plan} reads a map and returns a decision, {@link #applyTo}
 * writes it.
 */
public final class SkinMigration {

    public static final String KEY_SKIN = "ui.skin";
    public static final String KEY_DESKTOP_THEME = "ui.desktopTheme";
    public static final String KEY_LEGACY_THEME = "ui.theme";

    /** What the migration decided, and what the window should say about it. */
    public static final class Result {
        public final boolean needed;
        public final String desktopTheme;
        public final String skin;
        public final String note;

        Result(boolean needed, String desktopTheme, String skin, String note) {
            this.needed = needed;
            this.desktopTheme = desktopTheme;
            this.skin = skin;
            this.note = note;
        }
    }

    private SkinMigration() { }

    /**
     * Decides what the settings should become. A file that already has both keys is left alone; a file with
     * only the old key keeps that theme on the desktop and is given a skin.
     */
    public static Result plan(Map<String, Object> raw, String defaultSkin) {
        String skin = str(raw, KEY_SKIN, "");
        String desktop = str(raw, KEY_DESKTOP_THEME, "");
        String legacy = str(raw, KEY_LEGACY_THEME, "");

        if (!skin.isEmpty() && !desktop.isEmpty()) {
            return new Result(false, desktop, skin, null);
        }
        String desktopOut = !desktop.isEmpty() ? desktop : (legacy.isEmpty() ? "" : legacy);
        String skinOut = !skin.isEmpty() ? skin : defaultSkin;
        StringBuilder note = new StringBuilder();
        if (desktop.isEmpty() && !legacy.isEmpty()) {
            note.append("Your desktop theme stays ").append(legacy)
                .append(", and the interface now uses its own skin (").append(skinOut)
                .append("). The two are separate from now on.");
        } else if (skin.isEmpty()) {
            note.append("The interface now uses its own skin (").append(skinOut)
                .append("). Your desktop theme is unchanged.");
        } else if (desktopOut.isEmpty()) {
            note.append("The interface keeps its skin (").append(skinOut)
                .append("). No desktop theme was recorded before, so the desktop keeps its default.");
        } else {
            note.append("Your desktop theme is recorded as ").append(desktopOut)
                .append("; the interface keeps its skin (").append(skinOut).append(").");
        }
        return new Result(true, desktopOut, skinOut, note.toString());
    }

    /** Applies the plan to the live settings and saves. The old key stays on disk, unread, so a downgrade loses nothing. */
    public static Result applyTo(Settings settings, String defaultSkin) {
        Map<String, Object> raw = flat(settings);
        Result r = plan(raw, defaultSkin);
        if (!r.needed) return r;
        if (!r.desktopTheme.isEmpty()) settings.set(KEY_DESKTOP_THEME, r.desktopTheme);
        settings.set(KEY_SKIN, r.skin);
        settings.save();
        Log.info("settings migrated to separate skin and desktop theme: skin=" + r.skin + " desktop=" + r.desktopTheme);
        return r;
    }

    /** The three keys as a flat map. Settings nests on dots, so they are read through its own accessors. */
    public static Map<String, Object> flat(Settings settings) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(KEY_SKIN, settings.getString(KEY_SKIN, ""));
        m.put(KEY_DESKTOP_THEME, settings.getString(KEY_DESKTOP_THEME, ""));
        m.put(KEY_LEGACY_THEME, settings.getString(KEY_LEGACY_THEME, ""));
        return m;
    }

    private static String str(Map<String, Object> m, String key, String def) {
        Object o = m == null ? null : m.get(key);
        if (o == null || o instanceof Map || o instanceof java.util.List) return def;
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? def : s;
    }

    /** The desktop theme to restore at startup, preferring the new key and falling back to the old one. */
    public static String desktopThemeFor(Map<String, Object> raw, String fallback) {
        String v = str(raw, KEY_DESKTOP_THEME, "");
        if (!v.isEmpty()) return v;
        String legacy = str(raw, KEY_LEGACY_THEME, "");
        return legacy.isEmpty() ? fallback : legacy;
    }

    /** The skin to restore at startup, or the fallback when the file has never been through the migration. */
    public static String skinFor(Map<String, Object> raw, String fallback) {
        String v = str(raw, KEY_SKIN, "");
        return v.isEmpty() ? fallback : v;
    }

    /** A copy of the two keys, for a report or a test. */
    public static Map<String, Object> describe(Map<String, Object> raw, String defaultSkin) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("skin", skinFor(raw, defaultSkin));
        out.put("desktopTheme", desktopThemeFor(raw, ""));
        out.put("legacyTheme", str(raw, KEY_LEGACY_THEME, ""));
        return out;
    }
}
