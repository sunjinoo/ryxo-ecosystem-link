package com.dsx.desktop.windows;

/**
 * Where the two clickable desktop surfaces go, decided without touching the platform.
 *
 * <p>The rule this encodes was learned from a real Windows run: a surface placed at the bottom of the window order is
 * behind the desktop's icon host and never receives a click, and two surfaces that overlap leave the lower one
 * unreachable. So a surface sits directly above the icon host - above the desktop, below ordinary windows - unless the
 * person asks for it above ordinary windows, and the dock is always left above the widgets, because the dock band
 * belongs to the dock even where a widget panel reaches into it.
 */
public final class LayerPlacement {

    private LayerPlacement() { }

    /** What a surface asks the window manager for. */
    public enum Level { DESKTOP, ABOVE_WINDOWS }

    /** Whether a surface goes above ordinary windows: its own switch, or the shared one it falls back to. */
    public static Level levelFor(boolean ownSwitch, boolean sharedSwitch) {
        return (ownSwitch || sharedSwitch) ? Level.ABOVE_WINDOWS : Level.DESKTOP;
    }

    /** The order the two surfaces are left in, lowest first. The dock ends up above the widgets. */
    public static String[] stack() { return new String[]{"widgets", "dock"}; }

    /**
     * True when the surface has to be inserted at the top of the ordinary order, which only happens when no window
     * sits above the icon host. Otherwise the surface is inserted under the window above the icon host, so it lands
     * directly above the icons and below everything else.
     */
    public static boolean insertAtTop(long windowAboveIconHost) {
        return windowAboveIconHost == 0;
    }

    /**
     * Whether the widget surface is put directly below the dock. Only when the two are at the same level: moving a
     * topmost window under a non-topmost one would quietly undo the person's "above ordinary windows" choice.
     */
    public static boolean orderWidgetsUnderDock(Level dock, Level widgets) { return dock == widgets; }

    /** One line a Windows run can quote, so the placement is evidence rather than a claim. */
    public static String describe(Level dock, Level widgets, long iconHost) {
        return "surfaces: dock " + word(dock) + ", widgets " + word(widgets)
                + ", stacked dock above widgets, anchored to the icon host "
                + (iconHost == 0 ? "(absent, so inserted at the top of the ordinary order)" : ("0x" + Long.toHexString(iconHost)));
    }

    private static String word(Level l) {
        return l == Level.ABOVE_WINDOWS ? "above ordinary windows" : "just above the desktop, below ordinary windows";
    }
}
