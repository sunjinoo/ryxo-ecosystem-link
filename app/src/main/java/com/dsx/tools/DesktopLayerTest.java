package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.ui.DsxApp;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * A desktop change has to reach the desktop. The layer used to stay closed until someone found the switch, so a
 * theme, a wallpaper fit or a skin mode changed a setting and nothing else. This holds the decision and the wiring.
 */
public final class DesktopLayerTest {
    public static void main(String[] a) throws Exception {
        int failures = 0;

        Path dir = Files.createTempDirectory("ryxo-layer-");
        Settings fresh = new Settings(dir.resolve("fresh.json"));
        Settings off = new Settings(dir.resolve("off.json"));
        off.set("ui.desktopLayer", false);
        off.save();
        Settings on = new Settings(dir.resolve("on.json"));
        on.set("ui.desktopLayer", true);
        on.save();

        Object[][] cases = {
            {"fresh settings on Windows", fresh, true, true},
            {"fresh settings elsewhere", fresh, false, false},
            {"turned off stays off", off, true, false},
            {"turned on elsewhere", on, false, true},
        };
        for (Object[] c : cases) {
            boolean got = DsxApp.desktopLayerEnabled((Settings) c[1], (Boolean) c[2]);
            boolean want = (Boolean) c[3];
            if (got != want) {
                System.out.println("FAIL  " + c[0] + ": wanted " + want + ", got " + got);
                failures++;
            }
        }
        if (failures == 0) System.out.println("PASS  the layer is on by default where it can exist, and a choice wins");

        String app = read("app/src/main/java/com/dsx/ui/DsxApp.java");
        String themes = read("app/src/main/java/com/dsx/ui/views/ThemesView.java");
        String desk = read("app/src/main/java/com/dsx/ui/views/DesktopView.java");
        String skins = read("app/src/main/java/com/dsx/ui/views/SkinLibraryView.java");
        String settingsView = read("app/src/main/java/com/dsx/ui/views/SettingsView.java");

        failures += check("a change with the layer closed rebuilds nothing",
                app.contains("if (!com.dsx.desktop.windows.DesktopLayerWindow.up()) {")
                        && app.contains("if (!com.dsx.desktop.windows.DesktopLayerWindow.up()) return;"));
        // The layer's liveness is its surface, not its background stage: the background hides itself on every Windows
        // start, so asking it said "nothing is showing" every time and each desktop change opened a new dock window.
        failures += check("the layer is asked whether a surface is up, not whether the background stage is showing",
                !app.contains("layerStage == null || !app.layerStage.isShowing()")
                        && app.contains("DesktopLayerWindow.up()"));
        String layerWindow = read("app/src/main/java/com/dsx/desktop/windows/DesktopLayerWindow.java");
        // The leak: a desktop change used to build a new dock window over the one that was up and leave the old one
        // drawing the previous theme underneath it.
        failures += check("a second layer is never built while a surface is up, and a leftover surface is closed",
                layerWindow.contains("public static boolean up()")
                        && layerWindow.contains("if (up()) {")
                        && layerWindow.contains("closeSurfaces("));
        failures += check("the switch turning off closes the surface windows, not only the background stage",
                layerWindow.contains("public static void closeAll()")
                        && app.contains("DesktopLayerWindow.closeAll()"));
        // A theme can change the height of the dock band, and the fit used to be the 400 ms tick's job alone.
        failures += check("the theme change fits the surface in the same frame",
                layerWindow.contains("fitNow();") && layerWindow.contains("public static boolean fitNow()"));
        failures += check("a change never turns the layer on or stores a choice",
                !app.contains("settings.set(\"ui.desktopLayer\""));
        failures += check("only the settings switch writes the choice",
                count(settingsView, "set(\"ui.desktopLayer\"") == 1
                        && count(themes + desk + skins + app, "set(\"ui.desktopLayer\"") == 0);
        failures += check("the app asks for the layer by the shared rule, not a bare false",
                app.contains("desktopLayerEnabled(ctx.settings"));
        failures += check("the settings switch shows the same rule", settingsView.contains("desktopLayerEnabled("));
        // The owner's order: a desktop theme changes the desktop, an application skin changes the interface only.
        failures += check("applying a desktop theme asks for the desktop, with its own background",
                count(themes, "applyDesktopTheme(") >= 1);
        failures += check("the desktop page asks for the desktop on every desktop control",
                count(desk, "refreshDesktop()") + count(desk, "applyDesktopTheme(") >= 7);
        failures += check("wallpaper fit on the themes page asks for the desktop",
                themes.contains("desktop.wallpaper.fit\", fit.getValue());\n                // the fit is a desktop setting"));
        failures += check("a skin never reaches the desktop: no layer, no wallpaper, no dock, no widgets",
                count(skins, "refreshDesktop") == 0 && count(skins, "applyDesktopTheme(") == 0
                        && count(themes, "refreshDesktopLayer()") == 0
                        && count(themes, "applyThemeWallpaper(") == 0
                        && count(themes, "applyDesktopTheme(") == 1);
        // The shell that keeps its icons in Progman paints the wallpaper itself, over every child it has, so a layer
        // parented to Progman renders and is never seen. The window that paints it is SHELLDLL_DefView, and a child of
        // that draws above the painting and below the icon list.
        String layer = read("app/src/main/java/com/dsx/desktop/windows/DesktopLayer.java");
        failures += check("the layer asks the icon view for its own surface before falling back to Progman",
                layer.contains("FindWindowEx(pm, null, \"SHELLDLL_DefView\", null)"));
        // The branch that returns the icon host when it covers the screen used to run first and answer "Progman" on a
        // shell where Progman holds the icons, so the search for the window that paints the wallpaper never ran.
        failures += check("a Progman icon host does not answer before the wallpaper's own window is looked for",
                layer.contains("handleOf(host) != handleOf(pm)") && layer.contains("defViewSurface(pm)"));
        // A surface that never appears is a question about what the shell created, so the shell is asked in both
        // documented forms and the WorkerW windows are written down before and after, not guessed at.
        failures += check("the shell is asked for a background layer in both forms, and the windows are written down",
                layer.contains("new WPARAM(0x0D)") && count(layer, "logWorkers(") >= 3);
        failures += check("the layer's place in its parent's z-order is written down after the attach",
                layer.contains("logPlacement(child, parent)") && layer.contains("SysListView32"));
        failures += check("a layer inside the icon view counts as attached",
                layer.contains("cls.equals(\"SHELLDLL_DefView\")"));
        String experience = read("app/src/main/java/com/dsx/desktop/DesktopExperience.java");
        failures += check("the path that paints the layer says which background it loaded",
                experience.contains("theme background \" + spec.key()"));

        System.out.println(failures == 0 ? "DesktopLayerTest: all checks passed" : "DesktopLayerTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }

    private static int count(String s, String needle) {
        int n = 0;
        for (int i = s.indexOf(needle); i >= 0; i = s.indexOf(needle, i + needle.length())) n++;
        return n;
    }

    private static String read(String rel) throws Exception {
        Path p = Paths.get(rel);
        if (!Files.exists(p)) p = Paths.get("..").resolve(rel);
        return Files.readString(p);
    }
}
