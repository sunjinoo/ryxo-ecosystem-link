package com.dsx.core;

import com.dsx.i18n.T;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A named snapshot of the parts of the desktop the user changes: the theme or composition in use,
 * the widgets and where they sit, the wallpaper and its fit, the language, the effects setting, and
 * which automation rules are on.
 *
 * A profile stores references, never copies of a theme: if the theme is later edited or removed, the
 * profile says so when it is applied instead of quietly applying something else.
 */
public final class Profile {

    public String id = "profile-" + (System.currentTimeMillis() % 1000000);
    public String name = "New profile";
    public String note = "";
    public long savedAt = System.currentTimeMillis();

    /** Id of the theme or composition this profile applies. */
    public String themeId = "";
    /** "skin", "component" or "composite", taken from the theme at capture time. */
    public String themeScope = "skin";

    public boolean reduceEffects;
    public String language = "en";

    public String wallpaper = "";
    public String wallpaperFit = "fill";

    public List<Map<String, Object>> widgets = new ArrayList<>();

    /** Rule id to enabled state, so a profile can turn whole sets of automation on or off. */
    public Map<String, Boolean> rulesEnabled = new LinkedHashMap<>();

    /** Named settings a profile also carries (gaming mode, notification and rotation preferences). */
    public Map<String, Object> preferences = new LinkedHashMap<>();

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("name", name);
        m.put("note", note);
        m.put("savedAt", savedAt);
        m.put("themeId", themeId);
        m.put("themeScope", themeScope);
        m.put("reduceEffects", reduceEffects);
        m.put("language", language);
        m.put("wallpaper", wallpaper);
        m.put("wallpaperFit", wallpaperFit);
        m.put("widgets", widgets);
        m.put("rulesEnabled", rulesEnabled);
        m.put("preferences", preferences);
        return m;
    }

    public static Profile fromMap(Map<String, Object> m) {
        Profile p = new Profile();
        p.id = Json.str(m, "id", p.id);
        p.name = Json.str(m, "name", p.name);
        p.note = Json.str(m, "note", "");
        p.savedAt = (long) Json.dbl(m, "savedAt", System.currentTimeMillis());
        p.themeId = Json.str(m, "themeId", "");
        p.themeScope = Json.str(m, "themeScope", "skin");
        p.reduceEffects = Json.bool(m, "reduceEffects", false);
        p.language = Json.str(m, "language", "en");
        p.wallpaper = Json.str(m, "wallpaper", "");
        p.wallpaperFit = Json.str(m, "wallpaperFit", "fill");
        for (Object o : Json.list(m, "widgets")) {
            if (o instanceof Map) {
                @SuppressWarnings("unchecked") Map<String, Object> w = (Map<String, Object>) o;
                p.widgets.add(w);
            }
        }
        Map<String, Object> prefs = Json.obj(m, "preferences");
        if (prefs != null) p.preferences.putAll(prefs);
        Map<String, Object> rules = Json.obj(m, "rulesEnabled");
        if (rules != null) {
            for (Map.Entry<String, Object> e : rules.entrySet()) {
                p.rulesEnabled.put(e.getKey(), e.getValue() instanceof Boolean ? (Boolean) e.getValue()
                        : Boolean.parseBoolean(String.valueOf(e.getValue())));
            }
        }
        return p;
    }

    /** One line the interface can show under the profile's name. */
    public String describe() {
        StringBuilder b = new StringBuilder();
        b.append(themeId.isEmpty() ? T.t("no theme recorded") : themeId);
        b.append(" - ").append(T.fmt(widgets.size() == 1 ? "{0} widget" : "{0} widgets", widgets.size()));
        b.append(" - ").append(wallpaper.isEmpty() ? T.t("no wallpaper change") : T.t("wallpaper"));
        b.append(" - ").append(reduceEffects ? T.t("effects off") : T.t("effects on"));
        b.append(" - ").append(language);
        if (!rulesEnabled.isEmpty()) b.append(" - ").append(T.fmt(rulesEnabled.size() == 1 ? "{0} rule" : "{0} rules", rulesEnabled.size()));
        if (!preferences.isEmpty()) b.append(" - ").append(T.fmt(preferences.size() == 1 ? "{0} preference" : "{0} preferences", preferences.size()));
        return b.toString();
    }
}
