package com.dsx.desktop;

import com.dsx.core.Json;
import javafx.scene.Parent;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Window effects, defined by a JSON file the owner can read, edit and export.
 *
 * <p>Everything here is applied by JavaFX itself, so every value is a real value. One thing is not:
 * JavaFX cannot blur whatever is behind the window. The file carries a {@code backgroundBlur} field
 * precisely so that this is stated rather than faked: it reports which platforms can do it through the
 * window manager (Windows 11 Mica/Acrylic, some Linux compositors) and says plainly when it cannot.
 */
public final class WindowEffects {

    public static final String FILE_NAME = "window-effects.json";

    public boolean enabled = true;
    public double windowOpacity = 0.985;
    public double cornerRadius = 16;
    public double shadowRadius = 26;
    public double shadowOpacity = 0.45;
    public double shadowOffsetY = 10;
    public String shadowColor = "#000000";
    public double contentInset = 0;

    /** Honest capability statement, read from the JSON so it travels with the definition. */
    public String backgroundBlur = "unavailable";

    public static WindowEffects defaults() {
        return new WindowEffects();
    }

    public static WindowEffects from(Map<String, Object> m) {
        WindowEffects w = defaults();
        if (m == null) return w;
        w.enabled = Json.bool(m, "enabled", w.enabled);
        w.windowOpacity = Json.dbl(m, "windowOpacity", w.windowOpacity);
        w.cornerRadius = Json.dbl(m, "cornerRadius", w.cornerRadius);
        w.shadowRadius = Json.dbl(m, "shadowRadius", w.shadowRadius);
        w.shadowOpacity = Json.dbl(m, "shadowOpacity", w.shadowOpacity);
        w.shadowOffsetY = Json.dbl(m, "shadowOffsetY", w.shadowOffsetY);
        w.shadowColor = Json.str(m, "shadowColor", w.shadowColor);
        w.contentInset = Json.dbl(m, "contentInset", w.contentInset);
        w.backgroundBlur = Json.str(m, "backgroundBlur", w.backgroundBlur);
        return w;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enabled", enabled);
        m.put("windowOpacity", windowOpacity);
        m.put("cornerRadius", cornerRadius);
        m.put("shadowRadius", shadowRadius);
        m.put("shadowOpacity", shadowOpacity);
        m.put("shadowOffsetY", shadowOffsetY);
        m.put("shadowColor", shadowColor);
        m.put("contentInset", contentInset);
        m.put("backgroundBlur", backgroundBlur);
        return m;
    }

    public String toJson() {
        return Json.write(toMap());
    }

    /** The file the app reads. Written with the defaults the first time, so there is always something to edit. */
    public static Path path() {
        return com.dsx.core.AppPaths.windowEffectsFile();
    }

    public static WindowEffects load() {
        Path p = path();
        try {
            if (Files.isRegularFile(p)) {
                return from(Json.parseObject(new String(Files.readAllBytes(p), StandardCharsets.UTF_8)));
            }
            WindowEffects w = defaults();
            save(w, p);
            return w;
        } catch (Exception e) {
            // a broken or unreadable file must never stop the app from opening
            System.err.println("window effects: falling back to defaults (" + e.getMessage() + ")");
            return defaults();
        }
    }

    public static void save(WindowEffects w, Path p) {
        try {
            if (p.getParent() != null) Files.createDirectories(p.getParent());
            Files.write(p, w.toJson().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("window effects: could not write " + p + " (" + e.getMessage() + ")");
        }
    }

    /** Applies the effects to a shown stage. Values outside a sane range are clamped, not trusted. */
    public void apply(Stage stage, Parent root) {
        apply(stage, root, false);
    }

    /**
     * The same, with the safe-mode and reduce-effects reduction taken into account.
     *
     * <p>The window's own drop shadow and the sub-1.0 root opacity are the heaviest things this window draws, and they
     * used to be applied whatever the setting said. Under a reduction neither is applied and the window is fully
     * opaque; the corner clip stays, because it is not an effect and without it the rounded corners go square.
     */
    public void apply(Stage stage, Parent root, boolean reduceEffects) {
        if (!shadowsAllowed(enabled, reduceEffects)) {
            if (stage != null) stage.setOpacity(1.0);
            if (root != null) {
                root.setEffect(null);
                if (!enabled) root.setClip(null);
                else applyClip(root);
            }
            return;
        }
        if (!enabled) {
            if (stage != null) stage.setOpacity(1.0);
            if (root != null) {
                root.setEffect(null);
                root.setClip(null);
            }
            return;
        }
        if (stage != null) {
            stage.setOpacity(clamp(windowOpacity, 0.5, 1.0));
        }
        if (root == null) return;

        if (shadowRadius > 0 && shadowOpacity > 0) {
            Color c = Color.web(shadowColor, clamp(shadowOpacity, 0.0, 1.0));
            DropShadow ds = new DropShadow(clamp(shadowRadius, 0, 80), 0, clamp(shadowOffsetY, -40, 40), c);
            root.setEffect(ds);
        } else {
            root.setEffect(null);
        }

        applyClip(root);
    }

    /**
     * The effects for the window as it is now: when the window fills the screen (maximised or full screen) it keeps
     * none of them.
     *
     * <p>A rounded corner clip on a maximised window leaves the desktop showing in the four screen corners, and a drop
     * shadow drawn outside a window that already reaches every edge reads as a dark border around a window that does
     * not fill the screen. Neither is an effect anybody asked for in that state, so both go, and the window is opaque
     * from edge to edge. Restoring the window puts them back exactly as the file describes them.
     */
    public void applyForWindowState(Stage stage, Parent root, boolean fillingScreen, boolean reduceEffects) {
        if (fillingScreen) {
            if (stage != null) stage.setOpacity(1.0);
            if (root != null) {
                root.setEffect(null);
                root.setClip(null);
            }
            return;
        }
        apply(stage, root, reduceEffects);
    }

    /** True when the shadow and the window opacity may be applied: the file enables them and nothing reduced them. */
    static boolean shadowsAllowed(boolean enabled, boolean reduceEffects) {
        return enabled && !reduceEffects;
    }

    private void applyClip(Parent root) {
        double r = clamp(cornerRadius, 0, 48);
        if (r > 0) {
            Rectangle clip = new Rectangle();
            clip.setArcWidth(r * 2);
            clip.setArcHeight(r * 2);
            clip.setWidth(Math.max(0, root.getLayoutBounds().getWidth()));
            clip.setHeight(Math.max(0, root.getLayoutBounds().getHeight()));
            root.layoutBoundsProperty().addListener((obs, was, now) -> {
                clip.setWidth(Math.max(0, now.getWidth()));
                clip.setHeight(Math.max(0, now.getHeight()));
            });
            root.setClip(clip);
        } else {
            root.setClip(null);
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
