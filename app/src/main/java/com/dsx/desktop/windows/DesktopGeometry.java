package com.dsx.desktop.windows;

import java.util.List;

/**
 * Where the desktop layer goes when the displays change: a monitor is plugged in or taken away, a resolution changes,
 * or the person moves the scale slider in Windows.
 *
 * <p>The layer covers the display the icons are on - the primary one - because that is the desktop Explorer draws.
 * A second screen keeps its own wallpaper from Explorer, and the layer does not stretch across the seam: a window
 * spanning two displays would put the dock at the bottom of whichever one is tallest, which is not where a dock goes.
 * What the second screen does change is everything else: the widget positions are re-clamped, and the surfaces are
 * re-fitted, so nothing is left off the desktop or half across the edge.
 *
 * <p>Pure: it takes the displays as numbers, so the two-screen and scale cases can be checked without a second monitor.
 */
public final class DesktopGeometry {

    private DesktopGeometry() { }

    /** One display as the toolkit reports it: its usable rectangle in layout units, and its scale. */
    public static final class Display {
        public final double x, y, width, height, scale;
        public final boolean primary;

        public Display(double x, double y, double width, double height, double scale, boolean primary) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.scale = scale <= 0 ? 1 : scale;
            this.primary = primary;
        }
    }

    /** The rectangle the layer and its surfaces use, and the scale they draw at. */
    public static final class Frame {
        public final double x, y, width, height, scale;
        public final int displays;

        Frame(double x, double y, double width, double height, double scale, int displays) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.scale = scale;
            this.displays = displays;
        }

        public String describe() {
            return Math.round(width) + "x" + Math.round(height) + " at " + Math.round(x) + "," + Math.round(y)
                    + ", scale " + scale + ", " + displays + (displays == 1 ? " display" : " displays");
        }
    }

    /** The layer's frame: the primary display when the toolkit names one, otherwise the first it reports. */
    public static Frame frame(List<Display> displays) {
        if (displays == null || displays.isEmpty()) return null;
        Display chosen = displays.get(0);
        for (Display d : displays) {
            if (d.primary) { chosen = d; break; }
        }
        return new Frame(chosen.x, chosen.y, chosen.width, chosen.height, chosen.scale, displays.size());
    }

    /** The rectangle covering every display, as {@code {x, y, width, height}}, or null when there is none. */
    public static double[] union(List<Display> displays) {
        if (displays == null || displays.isEmpty()) return null;
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (Display d : displays) {
            minX = Math.min(minX, d.x);
            minY = Math.min(minY, d.y);
            maxX = Math.max(maxX, d.x + d.width);
            maxY = Math.max(maxY, d.y + d.height);
        }
        return new double[]{minX, minY, maxX - minX, maxY - minY};
    }

    /**
     * Whether the desktop changed enough to move the layer: a display added or removed, a rectangle that moved or
     * resized by a whole layout unit, or a different scale. The scale matters even when the rectangle stays the same,
     * because 1920x1080 at 100% and at 200% are the same numbers on two very different screens.
     */
    public static boolean changed(Frame was, Frame now) {
        if (was == null || now == null) return was != now;
        if (was.displays != now.displays) return true;
        if (Math.abs(was.scale - now.scale) >= 0.01) return true;
        return Math.abs(was.x - now.x) >= 1 || Math.abs(was.y - now.y) >= 1
                || Math.abs(was.width - now.width) >= 1 || Math.abs(was.height - now.height) >= 1;
    }

    /** A size written for a scale-1 display, in the units the display it lands on actually uses. Never below one. */
    public static double scaled(double designSize, double scale) {
        if (scale <= 0) scale = 1;
        return Math.max(1, Math.round(designSize * scale));
    }

    /** One line for the log, naming what changed, so a Windows run can quote it. */
    public static String changeLine(Frame was, Frame now) {
        if (now == null) return "display changed: the toolkit reports no displays, so the layer stays as it was";
        if (was == null) return "display changed: the display is now " + now.describe();
        return "display changed: layer was " + was.describe() + ", now " + now.describe();
    }
}
