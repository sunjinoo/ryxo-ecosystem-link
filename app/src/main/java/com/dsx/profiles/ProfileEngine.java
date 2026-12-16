package com.dsx.profiles;

import com.dsx.i18n.T;

import com.dsx.automation.Rule;
import com.dsx.core.Log;
import com.dsx.core.Profile;
import com.dsx.desktop.WallpaperService;
import com.dsx.i18n.I18n;
import com.dsx.theme.Theme;
import com.dsx.theme.Themes;
import com.dsx.ui.AppContext;
import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetKind;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns the current state into a profile, and puts a profile back on the machine.
 *
 * Applying is not all-or-nothing and does not hide what it could not do: every step is reported as
 * applied or as failed with the reason, so the interface can show exactly what changed.
 */
public final class ProfileEngine {

    public static final class Applied {
        public final List<String> done = new ArrayList<>();
        public final List<String> failed = new ArrayList<>();
        public boolean ok() { return failed.isEmpty(); }
        public String summary() {
            String s = done.isEmpty() ? "Nothing was changed." : "Changed: " + String.join(T.listSep(), done) + ".";
            if (!failed.isEmpty()) s += " Not changed: " + String.join("; ", failed) + ".";
            return s;
        }
    }

    /** Settings a profile also carries, so switching a profile can switch these too. */
    public static final List<String> PREFERENCE_KEYS = List.of(
            "gaming.mode", "gaming.profile.quiet",
            "desktop.wallpaper.rotation.enabled", "desktop.wallpaper.rotation.minutes",
            "desktop.wallpaper.rotation.folder", "ui.startView", "studio.layout");

    private ProfileEngine() { }

    /** A copy of a profile under a new id and name. */
    public static Profile duplicate(Profile src, String name) {
        Profile p = Profile.fromMap(src.toMap());
        p.id = "profile-" + (System.currentTimeMillis() % 1000000);
        p.name = name == null || name.isBlank() ? src.name + " copy" : name.trim();
        p.savedAt = System.currentTimeMillis();
        return p;
    }

    /**
     * Checks a profile's contents and its dependencies before anything is applied or imported: the theme it
     * names, the entries its composition takes parts from, the wallpaper file, the widget kinds, the language
     * and the preference keys. Returns the problems in plain words; an empty list means everything resolves.
     */
    public static List<String> validate(Profile p) {
        List<String> problems = new ArrayList<>();
        if (p == null) { problems.add("The file did not contain a profile."); return problems; }
        if (p.name == null || p.name.isBlank()) problems.add("The profile has no name.");

        if (p.themeId == null || p.themeId.isBlank()) {
            problems.add("No theme is recorded, so nothing would be applied to the interface.");
        } else if (!Themes.exists(p.themeId)) {
            problems.add("The theme it names (" + p.themeId + ") is not in this build.");
        } else {
            Theme t = Themes.byId(p.themeId);
            if (t.isComposite() && t.baseId != null && !t.baseId.isBlank() && !Themes.exists(t.baseId)) {
                problems.add("The theme its composition stands on (" + t.baseId + ") is not in this build.");
            }
            if (t.parts != null) {
                for (Map.Entry<String, String> e : t.parts.entrySet()) {
                    if (!Themes.exists(e.getValue())) {
                        problems.add("The entry behind " + Theme.partName(e.getKey()) + " (" + e.getValue() + ") is not in this build.");
                    }
                }
            }
        }

        if (p.wallpaper != null && !p.wallpaper.isBlank() && !Files.isRegularFile(Paths.get(p.wallpaper))) {
            problems.add("The wallpaper file it names is not on this machine: " + p.wallpaper);
        }

        for (Map<String, Object> w : p.widgets) {
            String kind = String.valueOf(w.get("kind"));
            boolean known = false;
            for (WidgetKind k : WidgetKind.values()) if (k.name().equals(kind)) known = true;
            if (!known) problems.add("It names a widget this build does not have: " + kind + ".");
        }

        if (p.language != null && !p.language.isBlank()) {
            boolean known = false;
            for (com.dsx.i18n.I18n.Lang l : com.dsx.i18n.I18n.languages()) if (l.code.equals(p.language)) known = true;
            if (!known) problems.add("It names a language this build does not have: " + p.language + ".");
        }

        for (String key : p.preferences.keySet()) {
            if (!PREFERENCE_KEYS.contains(key)) problems.add("It carries a setting this build does not read: " + key + ".");
        }

        return problems;
    }

    /** The starter profiles the specification names, built from themes this build really ships. */
    public static List<Profile> presets() {
        List<Profile> out = new ArrayList<>();
        out.add(preset("Gaming", "gaming-red", true, new WidgetKind[]{WidgetKind.CPU, WidgetKind.MEMORY, WidgetKind.CLOCK}));
        out.add(preset("Work", "stealth-black", false, new WidgetKind[]{WidgetKind.CLOCK, WidgetKind.CALENDAR, WidgetKind.NOTES}));
        out.add(preset("Productivity", "minimal-professional", false, new WidgetKind[]{WidgetKind.CLOCK, WidgetKind.NOTES}));
        out.add(preset("Minimal", "obsidian-flat", true, new WidgetKind[]{WidgetKind.CLOCK}));
        out.add(preset("Entertainment", "cyberpunk-neon", false, new WidgetKind[]{WidgetKind.CLOCK, WidgetKind.MUSIC}));
        out.add(preset("Monitoring", "matrix-green", false, new WidgetKind[]{WidgetKind.CPU, WidgetKind.MEMORY, WidgetKind.NETWORK, WidgetKind.STORAGE}));
        return out;
    }

    private static Profile preset(String name, String themeId, boolean reduceEffects, WidgetKind[] kinds) {
        Profile p = new Profile();
        p.id = "preset-" + name.toLowerCase();
        p.name = name;
        p.note = "Starter profile";
        p.themeId = themeId;
        p.themeScope = "skin";
        p.reduceEffects = reduceEffects;
        int i = 0;
        for (WidgetKind kind : kinds) {
            Map<String, Object> w = new LinkedHashMap<>();
            w.put("id", kind.name().toLowerCase() + "-preset");
            w.put("kind", kind.name());
            w.put("x", 140.0 + i * 40);
            w.put("y", 140.0 + i * 40);
            switch (kind) {
                case CLOCK: w.put("w", 240.0); w.put("h", 110.0); break;
                case CALENDAR: w.put("w", 260.0); w.put("h", 240.0); break;
                case NOTES: w.put("w", 260.0); w.put("h", 200.0); break;
                default: w.put("w", 230.0); w.put("h", 120.0);
            }
            w.put("visible", true);
            w.put("text", "");
            p.widgets.add(w);
            i++;
        }
        return p;
    }

    /** Reads the live state into a new profile. */
    public static Profile capture(AppContext ctx, String name) {
        Profile p = new Profile();
        p.name = name == null || name.isBlank() ? "Profile " + ProfileStore.list().size() + 1 : name.trim();
        Theme t = ctx.themeEngine.current();
        if (t != null) {
            p.themeId = t.id == null ? "" : t.id;
            p.themeScope = t.scope == null ? "skin" : t.scope;
        }
        p.reduceEffects = ctx.themeEngine.reduceEffects();
        p.language = I18n.code();
        p.wallpaper = ctx.settings.getString("desktop.wallpaper.lastPath", "");
        p.wallpaperFit = ctx.settings.getString("desktop.wallpaper.fit", "fill");
        for (Widget w : ctx.widgets.widgets()) p.widgets.add(new LinkedHashMap<>(w.toMap()));
        for (Rule r : ctx.automation.rules()) p.rulesEnabled.put(r.id, r.enabled);
        for (String key : PREFERENCE_KEYS) {
            Object v = ctx.settings.get(key, null);
            if (v != null) p.preferences.put(key, v);
        }
        return p;
    }

    /** Puts the profile back: theme, effects, language, wallpaper, widgets, rule switches. */
    public static Applied apply(AppContext ctx, Profile p) {
        Applied a = new Applied();
        // keep what the machine looked like before this switch, so it can be put back
        ProfileStore.saveHistory(capture(ctx, "Before " + p.name));

        if (p.themeId != null && !p.themeId.isBlank()) {
            if (!Themes.exists(p.themeId)) {
                a.failed.add("the theme " + p.themeId + " is no longer in the library");
            } else {
                Theme t = Themes.byId(p.themeId);
                try {
                    if (t.isComposite()) {
                        int n = ctx.themeEngine.applyComposite(t);
                        for (String note : ctx.themeEngine.lastNotes()) a.failed.add(note);
                        a.done.add("theme " + p.themeId + " (" + n + (n == 1 ? " part" : " parts") + ")");
                    } else if ("component".equals(t.scope)) {
                        boolean ok = ctx.themeEngine.applyComponent(t);
                        if (ok) a.done.add("component " + p.themeId);
                        else a.failed.add("the component " + p.themeId + " has no surface in this application");
                    } else {
                        ctx.themeEngine.apply(t);
                        a.done.add("theme " + p.themeId);
                    }
                    ctx.settings.set("ui.theme", p.themeId);
                } catch (Exception e) {
                    Log.error("profile theme step failed", e);
                    a.failed.add("theme " + p.themeId + ": " + Log.describe(e));
                }
            }
        }

        try {
            ctx.themeEngine.setReduceEffects(p.reduceEffects);
            ctx.settings.set("ui.reduceEffects", p.reduceEffects);
            a.done.add(p.reduceEffects ? "reduced effects on" : "reduced effects off");
        } catch (Exception e) {
            a.failed.add("effects setting: " + Log.describe(e));
        }

        if (p.language != null && !p.language.isBlank() && !p.language.equals(I18n.code())) {
            I18n.set(p.language);
            ctx.settings.set("ui.language", I18n.code());
            a.done.add("language " + I18n.code());
        }

        if (p.wallpaper != null && !p.wallpaper.isBlank()) {
            Path image = Paths.get(p.wallpaper);
            if (!Files.isRegularFile(image)) {
                a.failed.add("the wallpaper file is missing: " + p.wallpaper);
            } else {
                WallpaperService.Result r = WallpaperService.apply(image, p.wallpaperFit);
                if (r.ok) {
                    ctx.settings.set("desktop.wallpaper.lastPath", p.wallpaper);
                    ctx.settings.set("desktop.wallpaper.fit", p.wallpaperFit);
                    a.done.add("wallpaper");
                } else {
                    a.failed.add("wallpaper: " + r.message);
                }
            }
        }

        try {
            List<Widget> widgets = new ArrayList<>();
            for (Map<String, Object> m : p.widgets) widgets.add(Widget.fromMap(m));
            ctx.widgets.replaceAll(widgets);
            a.done.add(widgets.size() + (widgets.size() == 1 ? " widget" : " widgets"));
        } catch (Exception e) {
            Log.error("profile widget step failed", e);
            a.failed.add("widgets: " + Log.describe(e));
        }

        if (p.rulesEnabled != null && !p.rulesEnabled.isEmpty()) {
            int changed = 0;
            for (Rule r : ctx.automation.rules()) {
                Boolean want = p.rulesEnabled.get(r.id);
                if (want != null && want != r.enabled) {
                    r.enabled = want;
                    changed++;
                }
            }
            if (changed > 0) {
                ctx.automation.save();
                a.done.add(changed + (changed == 1 ? " rule switched" : " rules switched"));
            }
        }

        if (p.preferences != null && !p.preferences.isEmpty()) {
            int changed = 0;
            for (Map.Entry<String, Object> e : p.preferences.entrySet()) {
                if (PREFERENCE_KEYS.contains(e.getKey())) {
                    ctx.settings.set(e.getKey(), e.getValue());
                    changed++;
                }
            }
            if (changed > 0) a.done.add(changed + (changed == 1 ? " preference" : " preferences"));
        }

        ctx.settings.set("profiles.active", p.id);
        ctx.settings.save();
        return a;
    }
}
