package com.dsx.chrome;

import com.dsx.core.Settings;

import java.util.ArrayList;
import java.util.List;

/**
 * Which chrome family a theme wears.
 *
 * <p>Every theme has one from the moment it is applied: the family is derived from the theme's own id, so the same
 * theme always opens in the same frame on every machine and nothing has to be written to disk for a theme the person
 * never touched. Choosing a different family for a theme is a choice, so that one is stored, per theme, in the same
 * settings file as everything else and travels with the export.
 */
public final class ChromeFamilies {

    private static final String KEY = "chrome.assign";

    private ChromeFamilies() { }

    /** The family a theme wears when nobody chose one: a stable function of the theme's id. */
    public static ChromeFamily defaultFor(String themeId) {
        if (themeId == null || themeId.isBlank()) return ChromeFamily.at(0);
        return ChromeFamily.at(themeId.hashCode() * 31 + 7);
    }

    /** The family a theme actually wears: the stored choice when there is one, otherwise the derived one. */
    public static ChromeFamily forTheme(Settings settings, String themeId) {
        String chosen = chosenId(settings, themeId);
        ChromeFamily f = ChromeFamily.byId(chosen);
        return f != null ? f : defaultFor(themeId);
    }

    /** The stored family id for this theme, or an empty string when the person never chose one. */
    public static String chosenId(Settings settings, String themeId) {
        if (settings == null || themeId == null) return "";
        for (Object o : settings.getList(KEY)) {
            String line = String.valueOf(o);
            int tab = line.indexOf('\t');
            if (tab <= 0) continue;
            if (line.substring(0, tab).equals(themeId)) return line.substring(tab + 1);
        }
        return "";
    }

    public static boolean isChosen(Settings settings, String themeId) {
        return !chosenId(settings, themeId).isEmpty();
    }

    /** Stores the choice for one theme, replacing any earlier one. Returns false when the id is not a family. */
    public static boolean assign(Settings settings, String themeId, String familyId) {
        if (settings == null || themeId == null || ChromeFamily.byId(familyId) == null) return false;
        List<Object> list = new ArrayList<>();
        for (Object o : settings.getList(KEY)) {
            String line = String.valueOf(o);
            int tab = line.indexOf('\t');
            if (tab > 0 && line.substring(0, tab).equals(themeId)) continue;
            list.add(line);
        }
        list.add(themeId + '\t' + familyId);
        settings.set(KEY, list);
        settings.save();
        return true;
    }

    /** Drops the stored choice, so the theme goes back to the family derived from its id. */
    public static void clear(Settings settings, String themeId) {
        if (settings == null || themeId == null) return;
        List<Object> list = new ArrayList<>();
        for (Object o : settings.getList(KEY)) {
            String line = String.valueOf(o);
            int tab = line.indexOf('\t');
            if (tab > 0 && line.substring(0, tab).equals(themeId)) continue;
            list.add(line);
        }
        settings.set(KEY, list);
        settings.save();
    }
}
