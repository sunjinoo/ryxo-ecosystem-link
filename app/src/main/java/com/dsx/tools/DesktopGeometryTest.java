package com.dsx.tools;

import com.dsx.desktop.windows.DesktopGeometry;
import com.dsx.desktop.windows.DesktopGeometry.Display;
import com.dsx.desktop.windows.DesktopGeometry.Frame;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks where the desktop layer goes when displays change: a second screen, a resolution change, a scale change.
 *
 * <p>No second monitor is needed: the displays go in as numbers, which is the whole reason the rule lives in its own
 * class instead of inside the window code. Whether a real machine reports two screens is a separate question, and the
 * answer here says so rather than pretending.
 */
public final class DesktopGeometryTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 0.001; }

    public static void main(String[] a) {
        Display only = new Display(0, 0, 1920, 1040, 1.0, true);
        Frame one = DesktopGeometry.frame(List.of(only));
        check("one display is the frame", one != null && near(one.x, 0) && near(one.width, 1920)
                && near(one.height, 1040) && near(one.scale, 1.0) && one.displays == 1);

        // A second screen: the layer stays on the primary, which is the display the icons are on.
        Display primary = new Display(0, 0, 1920, 1040, 1.0, true);
        Display right = new Display(1920, 0, 2560, 1400, 1.0, false);
        Frame two = DesktopGeometry.frame(List.of(primary, right));
        check("a second screen does not move the layer onto the seam: " + two.describe(),
                near(two.x, 0) && near(two.width, 1920) && two.displays == 2);
        double[] both = DesktopGeometry.union(List.of(primary, right));
        check("the whole desktop is the union when something needs it",
                both != null && near(both[0], 0) && near(both[2], 4480) && near(both[3], 1400));

        // The primary can be the right-hand screen, with negative coordinates for the one on its left.
        Display left = new Display(-1920, 200, 1920, 1080, 1.0, false);
        Display rightPrimary = new Display(0, 0, 2560, 1440, 1.5, true);
        Frame moved = DesktopGeometry.frame(List.of(left, rightPrimary));
        check("the layer follows the display Windows calls primary, wherever it sits: " + moved.describe(),
                near(moved.x, 0) && near(moved.y, 0) && near(moved.width, 2560) && near(moved.scale, 1.5));

        check("no displays means no frame, rather than a guessed one", DesktopGeometry.frame(new ArrayList<>()) == null);
        check("the union of nothing is nothing", DesktopGeometry.union(new ArrayList<>()) == null);

        // What counts as a change worth moving the layer for.
        Frame same = DesktopGeometry.frame(List.of(new Display(0, 0, 1920, 1040, 1.0, true)));
        check("the same desktop is not a change", !DesktopGeometry.changed(one, same));
        check("a resolution change is a change",
                DesktopGeometry.changed(one, DesktopGeometry.frame(List.of(new Display(0, 0, 2560, 1400, 1.0, true)))));
        check("a scale change is a change even when the rectangle is identical: 1920x1040 at 100% and at 200%",
                DesktopGeometry.changed(one, DesktopGeometry.frame(List.of(new Display(0, 0, 1920, 1040, 2.0, true)))));
        check("a second screen appearing is a change even when the primary is untouched",
                DesktopGeometry.changed(one, two));
        check("a hair of movement is not a change",
                !DesktopGeometry.changed(one, DesktopGeometry.frame(List.of(new Display(0.2, 0, 1920, 1040, 1.0, true)))));
        check("the first frame is a change from nothing", DesktopGeometry.changed(null, one));

        // Sizes written for a scale-1 display.
        check("a six-unit margin at 150% is nine units", near(DesktopGeometry.scaled(6, 1.5), 9));
        check("the same margin at 100% stays six", near(DesktopGeometry.scaled(6, 1.0), 6));
        check("a fractional scale rounds to a whole unit", near(DesktopGeometry.scaled(6, 1.25), 8));
        check("a size never collapses to nothing", DesktopGeometry.scaled(0.2, 1.0) >= 1);

        String line = DesktopGeometry.changeLine(one, moved);
        check("the change line names both the old and the new frame: " + line,
                line.contains("was") && line.contains("now") && line.contains("scale 1.5"));
        check("no displays is said plainly, not hidden",
                DesktopGeometry.changeLine(one, null).contains("no displays"));

        System.out.println(failures == 0 ? "DesktopGeometryTest: all checks passed"
                : "DesktopGeometryTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }
}
