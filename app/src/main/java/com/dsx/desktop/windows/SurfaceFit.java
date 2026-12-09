package com.dsx.desktop.windows;

import java.util.List;

/**
 * The window a surface needs so that only the pixels it actually draws can take a click.
 *
 * <p>A window covers a rectangle, and Windows hands a click inside that rectangle to the window whether or not anything
 * is painted there. A full-screen transparent window therefore eats every click on the desktop, and two of them on top
 * of each other eat each other's. The fix is to size each window to the part of the desktop it draws, which is what
 * this class works out: the smallest rectangle around the content, clamped to the display.
 *
 * <p>The scene inside the window keeps the size of the whole desktop, so the content is laid out exactly as before and
 * only the window changes: {@link #x} and {@link #y} are the corner of the desktop shown at the window's top-left.
 */
public final class SurfaceFit {

    /** Corner of the desktop shown at the window's top-left. */
    public final double x, y;
    /** Size of the window. */
    public final double width, height;

    private SurfaceFit(double x, double y, double width, double height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /** The smallest rectangle covering every rect, as {@code {x, y, width, height}}, or null when there is none. */
    public static double[] union(List<double[]> rects) {
        if (rects == null || rects.isEmpty()) return null;
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (double[] r : rects) {
            if (r == null || r.length < 4 || r[2] <= 0 || r[3] <= 0) continue;
            minX = Math.min(minX, r[0]);
            minY = Math.min(minY, r[1]);
            maxX = Math.max(maxX, r[0] + r[2]);
            maxY = Math.max(maxY, r[1] + r[3]);
        }
        if (minX > maxX || minY > maxY) return null;
        return new double[]{minX, minY, maxX - minX, maxY - minY};
    }

    /** A window around {@code content}, widened by {@code margin} for shadows, kept inside the display. */
    public static SurfaceFit fit(double[] content, double screenWidth, double screenHeight, double margin) {
        if (content == null || content.length < 4 || content[2] <= 0 || content[3] <= 0) return none();
        double m = Math.max(0, margin);
        double x = Math.floor(content[0] - m);
        double y = Math.floor(content[1] - m);
        double w = Math.ceil(content[0] + content[2] + m) - x;
        double h = Math.ceil(content[1] + content[3] + m) - y;
        if (x < 0) { w += x; x = 0; }
        if (y < 0) { h += y; y = 0; }
        if (x + w > screenWidth) w = screenWidth - x;
        if (y + h > screenHeight) h = screenHeight - y;
        return new SurfaceFit(x, y, Math.max(1, w), Math.max(1, h));
    }

    /** The whole display: used while a widget is being dragged, because it may travel anywhere. */
    public static SurfaceFit full(double screenWidth, double screenHeight) {
        return new SurfaceFit(0, 0, Math.max(1, screenWidth), Math.max(1, screenHeight));
    }

    /** One pixel in the corner: a surface with nothing to show takes no click at all. */
    public static SurfaceFit none() {
        return new SurfaceFit(0, 0, 1, 1);
    }

    public boolean sameAs(SurfaceFit other) {
        if (other == null) return false;
        return Math.abs(x - other.x) < 1 && Math.abs(y - other.y) < 1
                && Math.abs(width - other.width) < 1 && Math.abs(height - other.height) < 1;
    }

    @Override
    public String toString() {
        return "window " + Math.round(width) + "x" + Math.round(height) + " at desktop " + Math.round(x) + ","
                + Math.round(y);
    }
}
