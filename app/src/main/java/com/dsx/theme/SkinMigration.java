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
    /**
     * The desktop theme, in the key everything else already uses: the Desktop and Themes pages write it, the desktop
     * layer paints from it, and {@code --apply-theme} sets it. It used to be {@code ui.desktopTheme} here, a second key
     * for the same thing, so a theme applied from the command line was recorded where the layer never looked and the
     * next start announced the theme it had written itself as if the person had chosen something else.
     */
    public static final String KEY_DESKTOP_THEME = "desktop.experience.theme";
    /** The desktop theme key the last build wrote. Read as a fallback, never written. */
    public static final String KEY_LEGACY_DESKTOP_THEME = "ui.desktopTheme";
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
        String current = str(raw, KEY_DESKTOP_THEME, "");
        String older = str(raw, KEY_LEGACY_DESKTOP_THEME, "");
        // A file that has the skin and the desktop theme under the key the layer reads needs nothing. A file that has
        // the skin and only the old key does: the value is the same one, but it sits where nothing reads it, so it is
        // moved rather than declared fine.
        String desktop = !current.isEmpty() ? current : older;
        String legacy = str(raw, KEY_LEGACY_THEME, "");
        // The old single-theme key now holds an interface theme id, which is a different catalogue from the desktop
        // themes. Adopting one as a desktop theme wrote a value that cannot exist there, and the next start then told
        // the person their desktop theme was missing while the interface theme it named was applied.
        // When it is not a theme this build carries, it is not adopted: writing it would leave the desktop pointing at
        // a theme that cannot paint, and the next start would tell the person their desktop theme is missing. It is not
        // dropped silently either - the note below names it and names what the desktop shows instead, because a choice
        // replaced without being named is the one thing this class exists to prevent.
        String replaced = "";
        if (!legacy.isEmpty() && !desktopThemeInBuild(legacy)) {
            replaced = legacy;
            legacy = "";
        }

        if (!skin.isEmpty() && !current.isEmpty()) {
            return new Result(false, current, skin, null);
        }
        String desktopOut = !desktop.isEmpty() ? desktop : (legacy.isEmpty() ? "" : legacy);
        String skinOut = !skin.isEmpty() ? skin : defaultSkin;
        String note;
        if (desktop.isEmpty() && !replaced.isEmpty()) {
            // The theme the desktop will actually show, asked of the resolver the desktop itself asks, so this
            // sentence cannot be true in the code and false on the screen.
            String shown = com.dsx.desktop.DesktopThemes.keyFor(desktop);
            note = com.dsx.i18n.T.fmt("Your desktop theme was {0}, which this build no longer carries, so the desktop shows {1}. The interface now uses its own skin ({2}).", replaced, shown, skinOut);
        } else if (desktop.isEmpty() && !legacy.isEmpty()) {
            note = com.dsx.i18n.T.fmt("Your desktop theme stays {0}, and the interface now uses its own skin ({1}). The two are separate from now on.", legacy, skinOut);
        } else if (skin.isEmpty()) {
            note = com.dsx.i18n.T.fmt("The interface now uses its own skin ({0}). Your desktop theme is unchanged.", skinOut);
        } else if (desktopOut.isEmpty()) {
            // Nothing was recorded, so nothing was changed either: the desktop keeps the theme it would have shown
            // anyway, and that choice is written down. Announcing it was the first thing a new user saw, across the
            // top of the dashboard, which reads as the application complaining about itself.
            note = null;
        } else {
            note = com.dsx.i18n.T.fmt("Your desktop theme is recorded as {0}; the interface keeps its skin ({1}).", desktopOut, skinOut);
        }
        return new Result(true, desktopOut, skinOut, note);
    }

    /** Applies the plan to the live settings and saves. The old key stays on disk, unread, so a downgrade loses nothing. */
    public static Result applyTo(Settings settings, String defaultSkin) {
        Map<String, Object> raw = flat(settings);
        Result r = plan(raw, defaultSkin);
        if (!r.needed) return r;
        String desktop = r.desktopTheme;
        if (desktop.isEmpty()) {
            desktop = com.dsx.desktop.DesktopThemes.keyFor("");
        }
        if (!desktop.isEmpty()) settings.set(KEY_DESKTOP_THEME, desktop);
        settings.set(KEY_SKIN, r.skin);
        settings.save();
        Log.info("settings migrated to separate skin and desktop theme: skin=" + r.skin + " desktop=" + desktop);
        return new Result(true, desktop, r.skin, r.note);
    }

    /** The three keys as a flat map. Settings nests on dots, so they are read through its own accessors. */
    public static Map<String, Object> flat(Settings settings) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(KEY_SKIN, settings.getString(KEY_SKIN, ""));
        m.put(KEY_DESKTOP_THEME, settings.getString(KEY_DESKTOP_THEME, ""));
        m.put(KEY_LEGACY_DESKTOP_THEME, settings.getString(KEY_LEGACY_DESKTOP_THEME, ""));
        m.put(KEY_LEGACY_THEME, settings.getString(KEY_LEGACY_THEME, ""));
        return m;
    }

    /** Whether a key or number names a desktop theme this build carries. */
    private static boolean desktopThemeInBuild(String key) {
        for (com.dsx.desktop.DesktopThemeSpec t : com.dsx.desktop.DesktopThemes.ALL) {
            if (t.key().equals(key) || String.valueOf(t.number).equals(key)) return true;
        }
        return false;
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
        String older = str(raw, KEY_LEGACY_DESKTOP_THEME, "");
        if (!older.isEmpty()) return older;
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
        out.put("legacyDesktopTheme", str(raw, KEY_LEGACY_DESKTOP_THEME, ""));
        out.put("legacyTheme", str(raw, KEY_LEGACY_THEME, ""));
        return out;
    }
}
