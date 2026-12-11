package com.dsx.tools;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;

/**
 * A skin may not ask for a layout its own CSS contradicts.
 *
 * <p>A skin may not ask for a bar while its own CSS paints ".nav-rail" as a right-hand rail with a border down its
 * right edge. Two shipped skins did - obsidian-glass and graphite-pro - and Shell used to map RAIL_TOP onto the bottom
 * bar, so they drew their navigation along the bottom edge while their CSS said it was on the side: a visible fault
 * that only showed when one of them was the first skin applied in a session, because the next skin moved the rail back.
 *
 * <p>The owner has since answered: the side rail is what those two paint, and RAIL_TOP now means the top edge. Their
 * forms are the default side rail, so this is the plain rule again and there is no list of exceptions to grow stale.
 */
public final class SkinLayoutContradictionTest {
    private static int failed;


    public static void main(String[] a) {
        int contradictions = 0;
        for (AppSkin s : AppSkins.all()) {
            String css = s.extraCss == null ? "" : s.extraCss;
            boolean paintsSideRail = css.contains(".nav-rail")
                    && css.replace(" ", "").contains("-fx-border-color:transparentrgba");
            boolean asksForBar = s.layoutForm == AppSkin.LayoutForm.RAIL_TOP
                    || s.layoutForm == AppSkin.LayoutForm.BAR_BOTTOM;
            if (!(paintsSideRail && asksForBar)) continue;
            contradictions++;
            System.out.println("FAIL  " + s.id + " declares " + s.layoutForm + " and its CSS paints .nav-rail as a"
                    + " side rail, so the navigation is drawn in a slot its own stylesheet contradicts");
            failed++;
        }
        if (contradictions == 0) {
            System.out.println("PASS  no skin asks for a layout its own CSS contradicts");
        }
        System.out.println(failed == 0 ? "SKIN LAYOUT: all checks passed" : "SKIN LAYOUT: " + failed + " check(s) failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
