package com.dsx.desktop;

import com.dsx.core.Log;

/**
 * Keeps a desktop window off the taskbar and out of Alt-Tab.
 *
 * <p>A widget, the desktop layer and the dock are surfaces on the desktop, not applications. JavaFX gives them a
 * title and nothing else, so Windows gives each one a taskbar button and an Alt-Tab entry - the publisher's report
 * was exactly that: applying a skin opened what looked like a second copy of the app under the taskbar. The fix
 * belongs at the platform, in the extended window style, and not in each caller: {@code WS_EX_TOOLWINDOW} is the
 * documented flag for a window that is not an application window, and {@code WS_EX_APPWINDOW} is what puts it back
 * on the taskbar, so both are set deliberately here.
 *
 * <p>The call is made after the window is shown, because the handle only exists then. It reports whether the style
 * actually took, and the caller logs that, so a build on a machine where it did not take says so instead of looking
 * identical to one where it did.
 */
public final class WindowPresence {

    private static final String OS = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);

    /** WS_EX_TOOLWINDOW: the window does not appear in the taskbar or in Alt-Tab. */
    private static final int WS_EX_TOOLWINDOW = 0x00000080;
    /** WS_EX_APPWINDOW: forces a top-level window onto the taskbar; it has to be cleared, not only the other set. */
    private static final int WS_EX_APPWINDOW = 0x00040000;
    private static final int GWL_EXSTYLE = -20;

    private WindowPresence() { }

    /** Whether this machine has a taskbar to stay off. */
    public static boolean supported() { return OS.contains("win"); }

    /** Why it is not available. Written for the log, not the interface, so it is not a translated string. */
    public static String why() {
        if (supported()) return "";
        return "this build only sets the window styles on Windows";
    }

    /**
     * Takes the window with this title off the taskbar and out of Alt-Tab.
     *
     * <p>Returns true only when the style read back is the one that was written. A window that is not found, or a
     * platform that does not have the call, returns false and changes nothing, so a caller can tell the difference
     * between "it is a desktop window now" and "nothing happened".
     */
    public static boolean hideFromTaskbar(String windowTitle) {
        if (!supported() || windowTitle == null || windowTitle.isEmpty()) return false;
        try {
            com.sun.jna.platform.win32.User32 user32 = com.sun.jna.platform.win32.User32.INSTANCE;
            com.sun.jna.platform.win32.WinDef.HWND hwnd = user32.FindWindow(null, windowTitle);
            if (hwnd == null) {
                Log.warn("desktop window \"" + windowTitle + "\" was not found, so it could not be kept off the taskbar");
                return false;
            }
            int style = user32.GetWindowLong(hwnd, GWL_EXSTYLE);
            int next = (style | WS_EX_TOOLWINDOW) & ~WS_EX_APPWINDOW;
            if (next == style) return true;
            user32.SetWindowLong(hwnd, GWL_EXSTYLE, next);
            // A style change on a window that is already on screen is only applied to the frame when it is told to
            // recompute it; without this the taskbar button stays until the window is hidden and shown again.
            user32.SetWindowPos(hwnd, null, 0, 0, 0, 0,
                    com.sun.jna.platform.win32.WinUser.SWP_NOMOVE | com.sun.jna.platform.win32.WinUser.SWP_NOSIZE
                            | com.sun.jna.platform.win32.WinUser.SWP_NOZORDER
                            | com.sun.jna.platform.win32.WinUser.SWP_NOACTIVATE
                            | com.sun.jna.platform.win32.WinUser.SWP_FRAMECHANGED);
            boolean took = user32.GetWindowLong(hwnd, GWL_EXSTYLE) == next;
            if (!took) Log.warn("desktop window \"" + windowTitle + "\" did not accept the taskbar style");
            return took;
        } catch (Throwable t) {
            Log.warn("desktop window \"" + windowTitle + "\": the taskbar style call failed: " + Log.describe(t));
            return false;
        }
    }
}
