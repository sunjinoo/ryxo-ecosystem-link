package com.dsx.tools;

import com.dsx.desktop.windows.LayerPlacement;
import com.dsx.desktop.windows.SurfaceFit;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks the placement rules that decide whether a click reaches the dock, a widget or the desktop itself.
 *
 * <p>Every rule here comes from a Windows run that measured real clicks: at the bottom of the window order nothing
 * was clickable, two full-screen surfaces swallowed each other's clicks, and a click on the desktop reached nothing
 * because a window covered it without drawing anything there.
 */
public final class LayerPlacementTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 0.001; }

    public static void main(String[] a) {
        // The level: clickable without touching any setting, and above ordinary windows only when asked for.
        check("default level is the desktop, above the icon host",
                LayerPlacement.levelFor(false, false) == LayerPlacement.Level.DESKTOP);
        check("a surface's own switch puts it above ordinary windows",
                LayerPlacement.levelFor(true, false) == LayerPlacement.Level.ABOVE_WINDOWS);
        check("the shared switch still lifts a surface that has no switch of its own",
                LayerPlacement.levelFor(false, true) == LayerPlacement.Level.ABOVE_WINDOWS);
        check("nothing above the icon host means the top of the ordinary order",
                LayerPlacement.insertAtTop(0) && !LayerPlacement.insertAtTop(0x1234));
        String[] stack = LayerPlacement.stack();
        check("the dock is left above the widgets", stack.length == 2 && "dock".equals(stack[1])
                && "widgets".equals(stack[0]));

        // Union: the window has to cover every widget card, and nothing more.
        List<double[]> rects = new ArrayList<>();
        rects.add(new double[]{100, 200, 240, 120});
        rects.add(new double[]{400, 260, 240, 120});
        double[] u = SurfaceFit.union(rects);
        check("two cards make one rectangle", u != null && near(u[0], 100) && near(u[1], 200)
                && near(u[2], 540) && near(u[3], 180));
        check("no cards means no rectangle", SurfaceFit.union(new ArrayList<>()) == null);
        check("a card with no size is ignored",
                SurfaceFit.union(List.of(new double[]{10, 10, 0, 50})) == null);

        // Fitting: a window around the content, never bigger than the display.
        SurfaceFit band = SurfaceFit.fit(new double[]{0, 1000, 1920, 80}, 1920, 1080, 6);
        check("the dock band window is the band and stays on the display: " + band,
                near(band.x, 0) && near(band.y, 994) && near(band.width, 1920) && near(band.height, 86));
        SurfaceFit card = SurfaceFit.fit(new double[]{400, 260, 240, 120}, 1920, 1080, 16);
        check("a card window keeps a margin for its shadow: " + card,
                near(card.x, 384) && near(card.y, 244) && near(card.width, 272) && near(card.height, 152));
        SurfaceFit corner = SurfaceFit.fit(new double[]{1900, 1060, 60, 60}, 1920, 1080, 16);
        check("content at the screen edge is not pushed off it: " + corner,
                near(corner.x, 1884) && near(corner.y, 1044)
                        && near(corner.x + corner.width, 1920) && near(corner.y + corner.height, 1080));
        SurfaceFit left = SurfaceFit.fit(new double[]{2, 300, 100, 100}, 1920, 1080, 16);
        check("content against the left edge starts at zero: " + left, near(left.x, 0) && near(left.width, 118));
        SurfaceFit nothing = SurfaceFit.fit(null, 1920, 1080, 16);
        check("nothing to show is a window that takes no click: " + nothing,
                near(nothing.width, 1) && near(nothing.height, 1));
        SurfaceFit whole = SurfaceFit.full(1920, 1080);
        check("a dragged widget gets the whole screen: " + whole,
                near(whole.x, 0) && near(whole.y, 0) && near(whole.width, 1920) && near(whole.height, 1080));
        check("an unchanged fit is not applied again", whole.sameAs(SurfaceFit.full(1920, 1080))
                && !whole.sameAs(card));

        check("the placement line names both levels", LayerPlacement.describe(
                LayerPlacement.Level.DESKTOP, LayerPlacement.Level.ABOVE_WINDOWS, 0x1a2b)
                .contains("above ordinary windows") && LayerPlacement.describe(
                LayerPlacement.Level.DESKTOP, LayerPlacement.Level.DESKTOP, 0x1a2b).contains("below ordinary windows"));

        // One killed layer must not stop the next one: a process table entry with no command line is stale.
        check("no process id means nothing is running", !com.dsx.desktop.windows.LayerProcess.running(0)
                && !com.dsx.desktop.windows.LayerProcess.running(-1)
                && !com.dsx.desktop.windows.LayerProcess.running(999999));
        check("this test process is not a desktop layer",
                !com.dsx.desktop.windows.LayerProcess.running(ProcessHandle.current().pid()));
        Process other = null;
        try {
            other = new ProcessBuilder("sleep", "5").start();
            check("an unrelated live process is not a desktop layer",
                    !com.dsx.desktop.windows.LayerProcess.running(other.pid()));
        } catch (Exception e) {
            check("an unrelated live process is not a desktop layer (could not start one: " + e.getMessage() + ")", false);
        } finally {
            if (other != null) other.destroyForcibly();
        }

        System.out.println(failures == 0 ? "LayerPlacementTest: all checks passed"
                : "LayerPlacementTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }
}
