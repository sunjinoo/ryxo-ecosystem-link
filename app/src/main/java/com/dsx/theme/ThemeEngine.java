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
    private boolean reduceEffects;
    private int generation;
    private String appCssUrl;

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

    public void apply(Theme t) {
        current = t;
        generation++;
        Path css = writeCss(t);
        for (Scene s : scenes) {
            if (css != null) attach(s, css);
        }
        Log.info("theme applied: " + t.id + " (" + t.name + "), reduceEffects=" + reduceEffects);
        for (Consumer<Theme> c : listeners) {
            try { c.accept(t); } catch (Exception e) { Log.error("theme listener failed", e); }
        }
    }

    private void applyTo(Scene s) {
        Path css = writeCss(current);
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

    private Path writeCss(Theme t) {
        try {
            Path dir = AppPaths.runtimeDir();
            Files.createDirectories(dir);
            // a new file name each generation so JavaFX cannot serve a cached stylesheet
            Path f = dir.resolve("theme-" + generation + ".css");
            Files.write(f, t.toCss(reduceEffects).getBytes(StandardCharsets.UTF_8));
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
