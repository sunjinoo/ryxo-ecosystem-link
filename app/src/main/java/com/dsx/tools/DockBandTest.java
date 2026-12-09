package com.dsx.tools;

import com.dsx.desktop.DockBand;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks that the dock band owns its clicks whatever level the two surfaces are at.
 *
 * <p>Moving the dock up, or cutting a widget card short, would both change what the person sees and chose, so the band
 * is claimed instead: a press inside it is handed to the dock and starts nothing else.
 */
public final class DockBandTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] a) {
        List<DockBand.Item> items = new ArrayList<>();
        items.add(new DockBand.Item("dashboard", 600, 900, 62, 54));
        items.add(new DockBand.Item("themes", 672, 900, 62, 54));
        DockBand band = new DockBand(0, 892, 1400, 80, items);

        check("the band covers the whole strip", band.contains(10, 950) && band.contains(1390, 900));
        check("outside the strip is not the band", !band.contains(10, 800) && !band.contains(1450, 950));
        check("a point on an item names its page", "themes".equals(band.viewAt(700, 920)));
        check("the first item is found too", "dashboard".equals(band.viewAt(610, 910)));
        check("a point in the band but on no item names nothing, and is still the band's",
                band.viewAt(400, 950) == null && band.contains(400, 950));

        // Nothing installed: nothing is owned, so a widget outside the layer behaves as it always did.
        DockBand.clear();
        check("with no dock installed the band owns nothing", !DockBand.owns(700, 920) && !DockBand.clickAt(700, 920));

        final List<String> opened = new ArrayList<>();
        DockBand.install(() -> band, opened::add);
        check("an installed band owns a click on an item", DockBand.owns(700, 920));
        check("that click opens the item's page", DockBand.clickAt(700, 920) && opened.equals(List.of("themes")));
        check("a click in the gap is consumed and opens nothing",
                DockBand.clickAt(400, 950) && opened.equals(List.of("themes")));
        check("a click outside the band is not the dock's",
                !DockBand.clickAt(400, 800) && opened.equals(List.of("themes")));
        DockBand.clear();
        check("clearing the band leaves nothing behind", !DockBand.owns(700, 920));

        System.out.println(failures == 0 ? "DockBandTest: all checks passed"
                : "DockBandTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }
}
