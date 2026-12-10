package com.dsx.tools;

import com.dsx.desktop.windows.LayerPlacement;
import com.dsx.desktop.windows.LayerPlacement.Level;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Checks that a click on a dock item opens the app, not only the page behind it.
 *
 * <p>The Windows run that found this measured it exactly: a click in the dock band reached the dock and the app logged
 * a page change, while the window stayed minimised. The wiring is what can be checked here; whether Windows raises the
 * window is a measurement for that machine, and the ledger says so.
 */
public final class DockClickTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    private static String read(String path) throws Exception {
        return Files.readString(Path.of(path));
    }

    public static void main(String[] a) throws Exception {
        String dock = read("app/src/main/java/com/dsx/desktop/DesktopExperience.java");
        String app = read("app/src/main/java/com/dsx/ui/DsxApp.java");
        String shell = read("app/src/main/java/com/dsx/ui/Shell.java");
        String layer = read("app/src/main/java/com/dsx/desktop/windows/DesktopLayerWindow.java");

        // The dock item: the page, and then the window.
        int show = dock.indexOf("shell.show(it.view());");
        int forward = dock.indexOf("shell.bringForward();");
        check("a dock item switches the page and then brings the window forward",
                show > 0 && forward > show);

        // Bringing forward: restore first, because showing a minimised window leaves it minimised on Windows.
        int restore = app.indexOf("stage.setIconified(false)");
        int shown = app.indexOf("stage.show()", app.indexOf("static void bringForward(Stage stage)"));
        int front = app.indexOf("stage.toFront()", app.indexOf("static void bringForward(Stage stage)"));
        check("a minimised window is restored, not only shown", restore > 0);
        check("the restore happens before the window is raised", restore > 0 && front > restore);
        check("a window that was closed to the tray is shown again", shown > 0);
        check("the window is put in front and focused", front > 0
                && app.indexOf("stage.requestFocus()", front) > front);

        // One implementation, so the tray icon and a second launch cannot drift away from the dock.
        check("the shell brings the app window forward through the same method",
                shell.contains("public void bringForward()") && shell.contains("DsxApp.bringForward(stage)"));
        int callSites = app.split("bringForward\\(stage\\)", -1).length - 1;
        check("the tray icon and the second launch both use it: " + callSites + " call sites", callSites >= 2);
        check("no path raises the window by hand any more", !app.contains("stage.toFront();\n                        stage.requestFocus();"));

        // Two surfaces at the same level: the dock goes on top, so the dock band is the dock's.
        check("the widget surface is ordered under the dock when both sit at the same level",
                LayerPlacement.orderWidgetsUnderDock(Level.ABOVE_WINDOWS, Level.ABOVE_WINDOWS)
                        && LayerPlacement.orderWidgetsUnderDock(Level.DESKTOP, Level.DESKTOP));
        check("a topmost widget surface is never pushed under a desktop-level dock",
                !LayerPlacement.orderWidgetsUnderDock(Level.DESKTOP, Level.ABOVE_WINDOWS));
        // The layer does not call the rule above with two levels any more, because it has only one level to give: it
        // computes one level for the dock and the widget surface together and applies it to both. So the check is the
        // guarantee the layer now makes - one computed level, and the same value reaching both surfaces - rather than a
        // call with argument names that no longer exist. LayerPlacement.orderWidgetsUnderDock is left unused by this.
        check("the layer derives the dock and widget levels from one computed level",
                layer.contains("LayerPlacement.levelFor(")
                        && layer.contains("DesktopLayer.placeSurface(dock, level == LayerPlacement.Level.ABOVE_WINDOWS)"));
        check("and the log line describes that same level for both surfaces",
                layer.contains("LayerPlacement.describe(level, level, iconHost)"));

        System.out.println(failures == 0 ? "DockClickTest: all checks passed"
                : "DockClickTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }
}
