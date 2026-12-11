package com.dsx.desktop;

/**
 * Makes a window ignore the mouse, so clicks land on whatever is underneath it.
 *
 * This is the one part of the widget behaviour that the toolkit does not offer, so it goes to the platform: the
 * extended window style on Windows, and nowhere else yet. {@link #supported()} answers for this machine, and
 * {@link #apply} answers whether it actually managed it, so the menu can say what happened instead of pretending.
 */
public final class ClickThrough {

    private static final String OS = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);

    private ClickThrough() { }

    /** Whether this machine can make a window ignore the mouse. */
    public static boolean supported() { return OS.contains("win"); }

    /** Why it is not available, for the places that have to say so. */
    public static String why() {
        if (supported()) return "";
        return com.dsx.i18n.T.t("Passing clicks through needs the platform's own window styles, which this build only sets on Windows.");
    }

    /**
     * Turns the mouse pass-through on or off for the window with this title.
     * Returns true only when the platform call actually succeeded.
     */
    public static boolean apply(String windowTitle, boolean through) {
        if (!supported()) return false;
        try {
            com.sun.jna.platform.win32.User32 user32 = com.sun.jna.platform.win32.User32.INSTANCE;
            com.sun.jna.platform.win32.WinDef.HWND hwnd = user32.FindWindow(null, windowTitle);
            if (hwnd == null) return false;
            int style = user32.GetWindowLong(hwnd, com.sun.jna.platform.win32.WinUser.GWL_EXSTYLE);
            int transparent = com.sun.jna.platform.win32.WinUser.WS_EX_TRANSPARENT
                    | com.sun.jna.platform.win32.WinUser.WS_EX_LAYERED;
            int next = through ? (style | transparent) : (style & ~transparent);
            user32.SetWindowLong(hwnd, com.sun.jna.platform.win32.WinUser.GWL_EXSTYLE, next);
            user32.SetWindowPos(hwnd, null, 0, 0, 0, 0,
                    com.sun.jna.platform.win32.WinUser.SWP_NOMOVE | com.sun.jna.platform.win32.WinUser.SWP_NOSIZE
                            | com.sun.jna.platform.win32.WinUser.SWP_NOZORDER
                            | com.sun.jna.platform.win32.WinUser.SWP_FRAMECHANGED);
            return user32.GetWindowLong(hwnd, com.sun.jna.platform.win32.WinUser.GWL_EXSTYLE) == next;
        } catch (Throwable t) {
            return false;
        }
    }
}
