package com.dsx.tools;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;
import com.dsx.theme.Theme;

import java.util.Locale;

/**
 * Headless proof that every skin's dimmed ink clears 4.5:1 against every surface that skin paints it on.
 *
 * <p>The pixel sweep found seven light skins drawing their secondary text at 3.9-4.4:1 on white - the largest single
 * family in the whole sweep, 987 of 2665 readings. The declared dim colour sat just under the floor (aurora-flow's
 * light palette shipped #5F7C93, 4.38:1 on white) and anti-aliasing took the rest. This checks the declared colour
 * against all four surfaces of both palettes, for all twenty skins, so the family cannot come back by a new skin
 * picking a dim colour that looks right in the editor.
 *
 * <p>It reads the palette the stylesheet is built from, not a copy of it: the floor is applied where the palette is
 * constructed, so this case is red on a palette that skips it and green on one that does not.
 */
public final class SkinDimInkTest {

    private static final double FLOOR = 4.5;

    public static void main(String[] args) {
        int checked = 0;
        int failures = 0;
        for (AppSkin s : AppSkins.all()) {
            for (boolean dark : new boolean[]{true, false}) {
                if (!dark && !s.hasVariant()) continue;
                AppSkin.Palette p = s.palette(dark);
                String where = s.id + (dark ? " dark" : " light");
                String[][] grounds = {
                        {"bg", p.bg}, {"bgAlt", p.bgAlt}, {"surface", p.surface}, {"surfaceAlt", p.surfaceAlt}
                };
                for (String[] g : grounds) {
                    checked++;
                    double r = Theme.contrast(p.textDim, g[1]);
                    if (r < FLOOR) {
                        failures++;
                        System.out.printf(Locale.ROOT,
                                "BELOW %s %s: dim ink %s on %s %s is %.2f:1 (floor %.1f)%n",
                                where, g[0], p.textDim, g[0], g[1], r, FLOOR);
                    }
                }
            }
        }
        System.out.println(checked + " dim-ink readings over " + AppSkins.all().size()
                + " skins, " + failures + " below " + FLOOR + ":1");
        if (failures > 0) System.exit(1);
    }
}
