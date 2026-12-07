package com.dsx.appskin;

import com.dsx.core.AppPaths;
import com.dsx.core.Log;
import javafx.scene.Scene;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Applies an application skin to every live window.
 *
 * The skin's stylesheet is attached last, after the desktop theme's, so the interface is decided by the skin.
 * Nothing here reads or writes the desktop theme: the two systems meet only in the window, and the skin wins
 * inside it.
 */
public final class AppSkinEngine {

    private final List<Scene> scenes = new ArrayList<>();
    private final List<Consumer<AppSkin>> listeners = new CopyOnWriteArrayList<>();
    private AppSkin current = AppSkins.defaultSkin();
    private int generation;
    private String lastCss;

    public AppSkin current() { return current; }

    public int generation() { return generation; }

    public void addListener(Consumer<AppSkin> c) { listeners.add(c); }

    public void register(Scene s) {
        scenes.add(s);
        String css = lastCss != null ? lastCss : current.toCss();
        Path p = write(css);
        if (p != null) attach(s, p);
    }

    /** Applies a skin by id. Returns false and changes nothing when that id is not in this build. */
    public boolean apply(String skinId) {
        AppSkin s = AppSkins.byId(skinId);
        if (s == null) {
            Log.warn("app skin " + skinId + " is not in this build; the current skin is kept");
            return false;
        }
        return apply(s);
    }

    public boolean apply(AppSkin s) {
        if (s == null) return false;
        lastCss = s.toCss();
        current = s;
        generation++;
        Path p = write(lastCss);
        for (Scene sc : scenes) if (p != null) attach(sc, p);
        Log.info("application skin applied: " + s.id);
        for (Consumer<AppSkin> c : listeners) {
            try { c.accept(s); } catch (Exception e) { Log.error("skin listener failed", e); }
        }
        return true;
    }

    private Path write(String css) {
        try {
            Path dir = AppPaths.runtimeDir();
            Files.createDirectories(dir);
            Path f = dir.resolve("appskin-" + generation + ".css");
            Files.write(f, css.getBytes(StandardCharsets.UTF_8));
            try {
                Files.deleteIfExists(dir.resolve("appskin-" + (generation - 2) + ".css"));
            } catch (Exception ignored) { }
            return f;
        } catch (Exception e) {
            Log.error("could not write the application skin stylesheet", e);
            return null;
        }
    }

    private void attach(Scene s, Path css) {
        String url = css.toUri().toString();
        s.getStylesheets().removeIf(u -> u.contains("/appskin-"));
        s.getStylesheets().add(url);
    }
}
