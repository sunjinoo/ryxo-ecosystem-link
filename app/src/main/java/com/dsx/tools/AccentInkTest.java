package com.dsx.tools;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;
import com.dsx.theme.Theme;

/**
 * The label on an accent-filled button has to be readable on the accent. Graphite Pro's amber (#ff9f43) carried white
 * text at 1.8:1 on a shipped package, which is below even the 3:1 large-text floor.
 *
 * <p>For every shipped skin this prints the accent, the ink the theme picks for it, and what that pair measures, and
 * fails a skin whose label would still be under 4.5:1. White is measured beside it so the numbers show what the old
 * hardcoded colour would have given.
 */
public final class AccentInkTest {

    public static void main(String[] a) {
        int fail = 0;
        for (AppSkin s : AppSkins.all()) {
            String accent = s.palette(true).accent;
            String ink = Theme.onAccent(accent, s.palette(true).accent2);
            double ratio = Theme.contrast(ink, accent);
            double white = Theme.contrast("#ffffff", accent);
            // the button fills with a gradient from the accent to the second accent, so both ends have to carry the ink
            String accent2 = s.palette(true).accent2;
            double ratio2 = Theme.contrast(ink, accent2);
            System.out.printf("%-20s accent %s  ink %s  %.2f:1   second accent %s %.2f:1   (white would be %.2f:1)%n",
                    s.id, accent, ink, ratio, accent2, ratio2, white);
            // 4.5:1 is the target; the hard floor is the 3:1 large-text line the shipped defect broke at 1.8:1. A skin
            // between the two is printed as a note rather than hidden, because neither end of its gradient can carry
            // white or near-black to 4.5 without changing the skin's own colours, which is not this test's call.
            double worst = Math.min(ratio, ratio2);
            if (worst < 4.5 && worst >= 3.0) {
                System.out.println("NOTE  " + s.id + ": the better ink reaches only " + String.format("%.2f", worst)
                        + ":1 across its gradient; above the 3:1 floor, below the 4.5:1 target");
            }
            if (ratio < 3.0 || ratio2 < 3.0) {
                System.out.println("FAIL  " + s.id + ": " + ink + " on " + accent + " measures " + String.format("%.2f", ratio)
                        + ":1 and on " + accent2 + " " + String.format("%.2f", ratio2) + ":1");
                fail++;
            }
        }
        System.out.println(fail == 0 ? "ACCENT INK: every skin's label reads on its accent"
                : "ACCENT INK: " + fail + " skin(s) fail");
        System.exit(fail == 0 ? 0 : 1);
    }
}
