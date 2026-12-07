package com.dsx.profiles;

import com.dsx.automation.Rule;
import com.dsx.core.Log;
import com.dsx.core.Profile;
import com.dsx.desktop.WallpaperService;
import com.dsx.i18n.I18n;
import com.dsx.theme.Theme;
import com.dsx.theme.Themes;
import com.dsx.ui.AppContext;
import com.dsx.widgets.Widget;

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
            String s = done.isEmpty() ? "Nothing was changed." : "Changed: " + String.join(", ", done) + ".";
            if (!failed.isEmpty()) s += " Not changed: " + String.join("; ", failed) + ".";
            return s;
        }
    }

    private ProfileEngine() { }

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
        return p;
    }

    /** Puts the profile back: theme, effects, language, wallpaper, widgets, rule switches. */
    public static Applied apply(AppContext ctx, Profile p) {
        Applied a = new Applied();

        if (p.themeId != null && !p.themeId.isBlank()) {
            Theme t = Themes.byId(p.themeId);
            if (t == null) {
                a.failed.add("the theme " + p.themeId + " is no longer in the library");
            } else {
                try {
                    if (t.isComposite()) {
                        int n = ctx.themeEngine.applyComposite(t);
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

        ctx.settings.save();
        return a;
    }
}
