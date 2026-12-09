package com.dsx.theme;

import javafx.application.Platform;
import javafx.scene.Scene;

import java.util.ArrayList;
import java.util.List;

/**
 * The one place that decides which stylesheets a scene carries and in which order.
 *
 * <p>Two engines used to compose this list independently: the theme engine replaced the whole list with the
 * application sheet and the theme's, which silently dropped the skin's sheet, and the skin engine appended its own
 * sheet after whatever was there. They disagreed, and the disagreement was invisible until it was measured.
 *
 * <p>The rule now lives here, once:
 * <ul>
 *   <li>A theme that has been chosen owns the interface chrome, so the scene carries the application sheet and the
 *       theme's own sheet, in that order, and the skin's sheet is not attached: a skin's stylesheet writes literal
 *       colours and would paint over the theme.</li>
 *   <li>With no theme chosen, which is the default first run, the scene carries exactly what it carried before:
 *       the application sheet, the theme's sheet with its interface rules removed, then the skin's sheet last.</li>
 * </ul>
 */
public final class SceneStyles {

    private static final List<Scene> scenes = new ArrayList<>();
    private static String appCssUrl;
    private static String themeCssUrl;
    private static String skinCssUrl;
    private static boolean themeChosen;
    private static Theme governing;

    private SceneStyles() {
    }

    /** True when the person has chosen a theme, so the theme rather than the skin owns the interface chrome. */
    public static boolean themeChosen() {
        return themeChosen;
    }

    /**
     * The theme that owns the interface right now, or null when a skin does.
     *
     * <p>Some colours cannot be delivered by a stylesheet: an inline style outranks every sheet, and a canvas ring or
     * bar is painted from Java. Those callers ask here who owns the interface instead of asking the skin engine,
     * which answered with the skin's palette even while a theme was painting the rest of the window.
     */
    public static Theme governing() {
        return themeChosen ? governing : null;
    }

    /** Records which theme the theme engine last applied. */
    public static void setGoverning(Theme t) {
        governing = t;
    }

    public static void setThemeChosen(boolean chosen) {
        if (themeChosen == chosen) return;
        themeChosen = chosen;
        recomposeAll();
    }

    public static void register(Scene scene) {
        if (scene == null || scenes.contains(scene)) return;
        scenes.add(scene);
        recompose(scene);
    }

    public static void setAppCss(String url) {
        appCssUrl = url;
        recomposeAll();
    }

    public static void setThemeCss(String url) {
        themeCssUrl = url;
        recomposeAll();
    }

    public static void setSkinCss(String url) {
        skinCssUrl = url;
        recomposeAll();
    }

    private static void recomposeAll() {
        for (Scene s : new ArrayList<>(scenes)) recompose(s);
    }

    private static void recompose(Scene scene) {
        Runnable r = () -> {
            List<String> sheets = new ArrayList<>(3);
            if (appCssUrl != null && !appCssUrl.isBlank()) sheets.add(appCssUrl);
            if (themeCssUrl != null && !themeCssUrl.isBlank()) sheets.add(themeCssUrl);
            if (!themeChosen && skinCssUrl != null && !skinCssUrl.isBlank()) sheets.add(skinCssUrl);
            scene.getStylesheets().setAll(sheets);
        };
        if (Platform.isFxApplicationThread()) r.run();
        else Platform.runLater(r);
    }
}
