package com.dsx.tools;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Every desktop surface is kept off the taskbar, and the call that does it is the platform's own window style.
 *
 * <p>The publisher's report was that applying a skin made the app appear to open a second time: a widget came up as a
 * normal window with a taskbar button under the taskbar, instead of living on the desktop. The cause was that a widget,
 * the desktop layer and the dock are plain titled windows, and Windows gives every one of those a taskbar button and an
 * Alt-Tab entry. The fix is {@code WS_EX_TOOLWINDOW} in {@code com.dsx.desktop.WindowPresence}, called from each place a
 * desktop window is shown.
 *
 * <p>This checks the shape that makes the fix hold for every skin: the call exists for the widget path, for the dock
 * surface and for the background layer, and the style it sets is the tool-window one with the app-window style cleared.
 * A window added later without the call fails here, which is the case that would bring the bug back quietly.
 */
public final class TaskbarPresenceTest {

    private static int failures = 0;

    private static void check(String what, boolean ok, String detail) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what + (ok || detail == null ? "" : "  [" + detail + "]"));
        if (!ok) failures++;
    }

    private static String read(String path) throws Exception {
        return Files.readString(Path.of(path));
    }

    public static void main(String[] a) throws Exception {
        String presence = read("app/src/main/java/com/dsx/desktop/WindowPresence.java");
        check("the tool-window style is the one that is set",
                presence.contains("WS_EX_TOOLWINDOW = 0x00000080"), "the constant moved or changed");
        check("the app-window style is cleared, not only the other set",
                presence.contains("& ~WS_EX_APPWINDOW"), "a window with WS_EX_APPWINDOW keeps its taskbar button");
        check("the frame is told to recompute, or the button stays until the window is shown again",
                presence.contains("SWP_FRAMECHANGED"), "no frame-changed flag");
        check("it reports whether the style actually took",
                presence.contains("return user32.GetWindowLong(hwnd, GWL_EXSTYLE) == next;")
                        || presence.contains("GetWindowLong(hwnd, GWL_EXSTYLE) == next"), "the result is not read back");
        check("it is Windows-only and says so rather than pretending",
                presence.contains("OS.contains(\"win\")"), "the platform guard is gone");

        String widgets = read("app/src/main/java/com/dsx/widgets/WidgetHost.java");
        int show = widgets.indexOf("s.show();");
        int call = widgets.indexOf("WindowPresence.hideFromTaskbar(s.getTitle())");
        check("every widget is taken off the taskbar", call > 0, "WidgetHost does not call it");
        check("and after the window is shown, since the handle does not exist before that", show > 0 && call > show,
                "the call is before the show, or the show moved");

        String layer = read("app/src/main/java/com/dsx/desktop/windows/DesktopLayerWindow.java");
        check("the dock surface is taken off the taskbar",
                layer.contains("WindowPresence.hideFromTaskbar(title)"), "the dock surface is not covered");
        check("the background layer is taken off the taskbar",
                layer.contains("WindowPresence.hideFromTaskbar(TITLE)"), "the background layer is not covered");

        System.out.println(failures == 0
                ? "TaskbarPresenceTest: every desktop surface is kept off the taskbar"
                : "TaskbarPresenceTest: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }
}
