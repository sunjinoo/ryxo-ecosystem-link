package com.dsx.tools;

import com.dsx.ui.StartWindow;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Where the main window opens, whether it opens at all, and the console launcher's two paths.
 *
 * <p>Three of the four defects the Windows run found are decided before any window exists, so they are decided by
 * {@link StartWindow} and checked here without one: the first run showing nothing but a tray icon, the window larger
 * than the screen with its title bar out of reach, and the teardown that ran against a context that was never built.
 */
public final class StartWindowTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] a) throws Exception {
        // The screen the runner measured: 1024x768, and the app asking for 1420x900.
        double[] fit = StartWindow.fitWindow(1420, 900, 0, 0, 1024, 768);
        check("a window larger than the screen is cut down to the screen",
                fit[2] == 1024 && fit[3] == 768);
        check("and opens at the top left of the usable area, not off it", fit[0] == 0 && fit[1] == 0);
        check("nothing of it hangs off the left or the top edge", fit[0] >= 0 && fit[1] >= 0);
        check("the minimum size cannot be larger than the screen",
                StartWindow.fitMinimum(1080, 1024) == 1024 && StartWindow.fitMinimum(700, 768) == 700);

        // A screen with a taskbar: the usable area starts below it and is shorter than the screen.
        double[] withBar = StartWindow.fitWindow(1420, 900, 0, 40, 1920, 1040);
        check("a window that fits keeps its size", withBar[2] == 1420 && withBar[3] == 900);
        check("and is centred in the usable area", Math.abs(withBar[1] - (40 + (1040 - 900) / 2.0)) < 1.0);
        check("the usable area's own origin is respected", withBar[0] == 250 && withBar[1] >= 40);

        // A screen smaller still: the window must fit it, not the other way round.
        double[] tiny = StartWindow.fitWindow(1420, 900, 0, 0, 800, 600);
        check("an 800x600 screen still gets a window that fits", tiny[2] == 800 && tiny[3] == 600);

        // Who sees a window at all.
        check("a normal start shows the window", !StartWindow.startsHidden(false, false, false, true, false));
        check("the sign-in entry keeps the window hidden", StartWindow.startsHidden(true, false, false, true, false));
        check("a first run shows the window even when it was started with the tray flag",
                !StartWindow.startsHidden(true, false, true, true, false));
        check("start-minimised hides the window on a normal start",
                StartWindow.startsHidden(false, true, false, true, false));
        check("a first run shows the window even with start-minimised on",
                !StartWindow.startsHidden(false, true, true, true, false));
        check("with no notification area to hide into, the window is shown",
                !StartWindow.startsHidden(true, true, false, false, false));
        check("a capture session shows its window", !StartWindow.startsHidden(true, true, false, true, true));

        // The three decisions are wired into the app, in the places they belong.
        String app = Files.readString(Path.of("app/src/main/java/com/dsx/ui/DsxApp.java"));
        check("the window is fitted to the screen before it is shown", app.contains("StartWindow.fitWindow("));
        check("the fit happens before the window is shown",
                app.indexOf("StartWindow.fitWindow(") < app.indexOf("        stage.show();"));
        check("the start-hidden decision is the shared one", app.contains("StartWindow.startsHidden("));
        int guard = app.indexOf("if (ctx == null) {");
        check("the teardown does nothing when this launch never built a context", guard > 0);
        check("and the guard sits before the first use of that context in the teardown",
                guard > 0 && guard < app.indexOf("ctx.settings.set(\"app.cleanExit\", true)"));
        check("the first run is read before the flag that records it is written",
                app.indexOf("firstRun = !settings.getBool(\"app.firstRunDone\", false);")
                        < app.indexOf("settings.set(\"app.firstRunDone\", true);"));

        // The console launcher sits in bin, and its runtime and libraries sit beside bin.
        String bat = Files.readString(Path.of("packaging/windows/ryxo.bat"));
        check("the console launcher builds its paths from the folder that holds bin",
                bat.contains("set \"HERE=%~dp0..\""));
        // The runtime and the libraries are named from the folder the launcher chose: the real one, or the ASCII
        // junction that reaches it when its own name cannot be used by the runtime.
        check("and asks for the runtime and the libraries there",
                bat.contains("\"%RUN%\\runtime\\bin\\java.exe\"") && bat.contains("\"%RUN%\\lib\\*\"")
                        && bat.contains("set \"RUN=%HERE%\""));
        check("the console launcher starts no copy of the app by a path inside bin",
                !bat.contains("%~dp0runtime") && !bat.contains("%~dp0lib"));

        System.out.println(failures == 0 ? "StartWindowTest: all checks passed"
                : "StartWindowTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }
}
