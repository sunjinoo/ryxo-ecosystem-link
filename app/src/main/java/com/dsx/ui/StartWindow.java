package com.dsx.ui;

/**
 * Where the main window opens, and whether it opens at all.
 *
 * <p>Both of these were wrong in ways a person sees on the first double-click: the window was left in the
 * notification area with nothing on screen to say the app had started, and on a small screen it opened larger than the
 * screen, with its title bar above the top edge and out of reach. Neither needs a window to decide, so both are decided
 * here, where they can be checked without one.
 */
public final class StartWindow {

    private StartWindow() { }

    /**
     * Whether this start leaves the main window in the notification area.
     *
     * <p>A first run always shows the window. Someone who has just double-clicked the shortcut and gets a tray icon,
     * a dock and nothing else reads that as a broken app, whatever the flags say. After the first run the window stays
     * hidden only when this start asked for it - the entry that starts the app at sign-in passes the tray flag - or
     * when the person has turned on start-minimised themselves.
     */
    public static boolean startsHidden(boolean trayFlag, boolean startMinimised, boolean firstRun,
                                       boolean trayAvailable, boolean capture) {
        // Nothing to hide into: without a notification area a hidden window is a window the person cannot reach.
        if (capture || !trayAvailable) return false;
        if (firstRun) return false;
        return trayFlag || startMinimised;
    }

    /**
     * The window rectangle for a screen: the size the app wants, cut down to what the screen can actually show, and
     * centred inside its usable area.
     *
     * <p>Returns {x, y, width, height}. A remembered or requested size larger than the screen used to be applied as it
     * was, which put the title bar off the top edge where it cannot be dragged back.
     */
    public static double[] fitWindow(double wantedWidth, double wantedHeight,
                                     double screenX, double screenY, double screenWidth, double screenHeight) {
        double w = Math.min(Math.max(wantedWidth, 1), Math.max(screenWidth, 1));
        double h = Math.min(Math.max(wantedHeight, 1), Math.max(screenHeight, 1));
        double x = screenX + Math.round((screenWidth - w) / 2.0);
        double y = screenY + Math.round((screenHeight - h) / 2.0);
        return new double[]{x, y, w, h};
    }

    /** A minimum size the screen can honour: asking for a 1080 wide minimum on a 1024 wide screen overflows it. */
    public static double fitMinimum(double wanted, double screen) {
        return Math.min(wanted, Math.max(screen, 1));
    }
}
