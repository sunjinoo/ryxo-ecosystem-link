package com.dsx.theme;

import com.dsx.core.AppPaths;
import com.dsx.core.Log;
import javafx.application.Platform;
import javafx.scene.Scene;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Applies a theme to every live scene by regenerating a stylesheet. Instant, app-wide, no restart. */
public final class ThemeEngine {
    private final List<Scene> scenes = new ArrayList<>();
    private final List<Consumer<Theme>> listeners = new CopyOnWriteArrayList<>();
    private Theme current = Themes.byId("stealth-black");
    private Theme base = Themes.byId("stealth-black");
    private boolean reduceEffects;
    private int generation;
    private String appCssUrl;
    private String lastCss;   // exactly what was last applied, so a late scene gets the same skin

    public void setAppCss(String url) { this.appCssUrl = url; }

    public Theme current() { return current; }

    public boolean reduceEffects() { return reduceEffects; }

    public void setReduceEffects(boolean v) {
        reduceEffects = v;
        apply(current);
    }

    public void addListener(Consumer<Theme> c) { listeners.add(c); }

    public void register(Scene s) {
        scenes.add(s);
        applyTo(s);
    }

    public void apply(String themeId) { apply(Themes.byId(themeId)); }

    public Theme base() { return base; }

    /**
     * The skin whose colours should be painted by code that draws (charts, sparklines, gauges). When a component
     * skin is active, that is the base skin: the component only owns the one element it names.
     */
    /** True when the active skin asks for the taskbar along the bottom of the window instead of the side. */
    public boolean taskbarAtBottom() {
        Theme t = current;
        if (t == null) return false;
        if (t.isComposite()) return t.parts.containsKey("taskbar-bottom");
        return "component".equals(t.scope) && "taskbar-bottom".equals(t.target);
    }

    public Theme paint() { return "component".equals(current.scope) ? base : current; }

    public void apply(Theme t) {
        if ("composite".equals(t.scope)) { applyComposite(t); return; }
        if ("component".equals(t.scope)) { applyComponent(t); return; }
        base = t;
        current = t;
        generation++;
        lastCss = t.toCss(reduceEffects);
        Path css = writeCss(lastCss);
        for (Scene s : scenes) {
            if (css != null) attach(s, css);
        }
        Log.info("theme applied: " + t.id + " (" + t.name + "), reduceEffects=" + reduceEffects);
        for (Consumer<Theme> c : listeners) {
            try { c.accept(t); } catch (Exception e) { Log.error("theme listener failed", e); }
        }
    }

    /**
     * Applies a saved arrangement: the full theme it stands on is regenerated in full, then each part it names is
     * restyled from the entry that part was taken from. Parts it does not name keep the base theme, which is what
     * the arrangement promises. Returns the number of parts actually applied, so the caller can say how many.
     */
    public int applyComposite(Theme comp) {
        Theme baseTheme = Themes.byId(comp.baseId == null ? "stealth-black" : comp.baseId);
        if (baseTheme == null || "component".equals(baseTheme.scope) || "composite".equals(baseTheme.scope)) {
            baseTheme = Themes.byId("stealth-black");
        }
        StringBuilder css = new StringBuilder(baseTheme.toCss(reduceEffects));
        int applied = 0;
        for (java.util.Map.Entry<String, String> e : comp.parts.entrySet()) {
            String sel = Theme.selectorFor(e.getKey());
            if (sel == null) continue;
            // any entry can give a part: a full theme gives that part in its own colours and geometry,
            // and a single-part entry gives the part it was authored for
            Theme src = Themes.byId(e.getValue());
            if (src == null) continue;
            String scoped = src.scopedCss(sel);
            if (scoped != null) {
                css.append("\n").append(scoped);
                applied++;
            }
        }
        if (comp.parts.containsKey("taskbar-bottom")) applied++;   // a layout part, applied by the window itself
        base = baseTheme;
        current = comp;
        generation++;
        lastCss = css.toString();
        Path path = writeCss(lastCss);
        for (Scene s : scenes) {
            if (path != null) attach(s, path);
        }
        Log.info("composite applied: " + comp.id + " over " + baseTheme.id + ", " + applied + " parts");
        for (Consumer<Theme> c : listeners) {
            try { c.accept(comp); } catch (Exception e) { Log.error("theme listener failed", e); }
        }
        return applied;
    }

    /**
     * Applies a component skin: the base skin is regenerated in full, then the component's own CSS is appended,
     * scoped to the one element it names. Returns false when this application has no surface for its target.
     */
    public boolean applyComponent(Theme comp) {
        String sel = Theme.selectorFor(comp.target);
        if (sel == null) {
            Log.warn("component skin " + comp.id + " targets '" + comp.target + "', which this application has no surface for");
            return false;
        }
        current = comp;
        generation++;
        lastCss = base.toCss(reduceEffects) + "\n" + comp.scopedCss(sel);
        Path file = writeCss(lastCss);
        for (Scene s : scenes) if (file != null) attach(s, file);
        Log.info("component skin applied: " + comp.id + " -> " + sel + " over base " + base.id);
        for (Consumer<Theme> c : listeners) {
            try { c.accept(comp); } catch (Exception e) { Log.error("theme listener failed", e); }
        }
        return true;
    }

    private void applyTo(Scene s) {
        Path css = writeCss(lastCss != null ? lastCss : current.toCss(reduceEffects));
        if (css != null) attach(s, css);
    }

    private void attach(Scene s, Path css) {
        Runnable r = () -> {
            List<String> sheets = new ArrayList<>();
            if (appCssUrl != null) sheets.add(appCssUrl);
            sheets.add(css.toUri().toString());
            s.getStylesheets().setAll(sheets);
        };
        if (Platform.isFxApplicationThread()) r.run();
        else Platform.runLater(r);
    }

    private Path writeCss(Theme t) { return writeCss(t.toCss(reduceEffects)); }

    private Path writeCss(String content) {
        try {
            Path dir = AppPaths.runtimeDir();
            Files.createDirectories(dir);
            // a new file name each generation so JavaFX cannot serve a cached stylesheet
            Path f = dir.resolve("theme-" + generation + ".css");
            Files.write(f, content.getBytes(StandardCharsets.UTF_8));
            if (generation > 3) {
                try { Files.deleteIfExists(dir.resolve("theme-" + (generation - 3) + ".css")); } catch (Exception ignored) { }
            }
            return f;
        } catch (Exception e) {
            Log.error("could not write theme stylesheet", e);
            return null;
        }
    }
}
