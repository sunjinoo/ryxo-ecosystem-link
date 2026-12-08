package com.dsx.tools;

import com.dsx.widgets.WidgetHost;
import javafx.geometry.Rectangle2D;

import java.util.List;

/**
 * Headless proof that a widget cannot be lost off the desktop: a position on a second screen is kept, a half-off
 * position the user chose is kept, and a position on a screen that no longer exists comes back onto the nearest one.
 */
public final class WidgetBoundsTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) {
        Rectangle2D left = new Rectangle2D(0, 0, 1920, 1080);
        Rectangle2D right = new Rectangle2D(1920, 0, 1280, 1024);
        List<Rectangle2D> two = List.of(left, right);
        double w = 300, h = 200;

        double[] onSecond = WidgetHost.clampToScreens(2400, 300, w, h, two);
        check("a widget on the second monitor keeps its place",
                onSecond[0] == 2400 && onSecond[1] == 300);

        double[] halfOff = WidgetHost.clampToScreens(-200, 500, w, h, two);
        check("a half-off position the user chose is kept", halfOff[0] == -200 && halfOff[1] == 500);

        double[] lost = WidgetHost.clampToScreens(4200, 200, w, h, two);
        check("a widget on a monitor that is gone comes back onto a visible one",
                lost[0] >= left.getMinX() && lost[0] + w <= right.getMaxX() && lost[1] >= 0);

        double[] lostAfterUnplug = WidgetHost.clampToScreens(2400, 300, w, h, List.of(left));
        check("unplugging the second monitor brings its widget back to the first: "
                        + (int) lostAfterUnplug[0] + "," + (int) lostAfterUnplug[1],
                lostAfterUnplug[0] >= 24 && lostAfterUnplug[0] + w <= left.getMaxX() - 24
                        && lostAfterUnplug[1] >= 24 && lostAfterUnplug[1] + h <= left.getMaxY() - 24);

        double[] above = WidgetHost.clampToScreens(400, -900, w, h, two);
        check("a widget dragged above the top edge is brought back down", above[1] >= 24);

        double[] biggerThanScreen = WidgetHost.clampToScreens(0, 0, 4000, 3000, List.of(left));
        check("a widget larger than the screen keeps its place while its corner is on screen",
                biggerThanScreen[0] == 0 && biggerThanScreen[1] == 0);

        double[] oversizedCornerOff = WidgetHost.clampToScreens(1900, 1060, 4000, 3000, List.of(left));
        check("an oversized widget whose corner slid off the edge is pulled back: "
                        + (int) oversizedCornerOff[0] + "," + (int) oversizedCornerOff[1],
                oversizedCornerOff[0] + 80 <= left.getMaxX() && oversizedCornerOff[1] + 40 <= left.getMaxY());

        double[] nowhere = WidgetHost.clampToScreens(100, 100, w, h, List.of());
        check("no screens reported leaves the position alone rather than moving it to nowhere",
                nowhere[0] == 100 && nowhere[1] == 100);

        System.out.println(failures == 0 ? "WidgetBoundsTest: all checks passed" : "WidgetBoundsTest: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }
}
