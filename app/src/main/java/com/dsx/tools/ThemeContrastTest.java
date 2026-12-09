package com.dsx.tools;

import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.DesktopThemes;

/**
 * The palette floor for all 300 themes: the reading ink has to clear 5.5:1 against both the wallpaper and the widget
 * panel, the internal gate's headroom over the 4.5:1 WCAG minimum. This is the palette pass; the rendered-pixel gate
 * still has to look at the themes it passes.
 */
public final class ThemeContrastTest {

    private static final double FLOOR = 5.5;
    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) {
        int themes = 0;
        double worst = Double.MAX_VALUE;
        String worstTheme = "";
        boolean allClear = true;
        for (DesktopThemeSpec t : DesktopThemes.ALL) {
            themes++;
            double onBackground = ThemeContrastReport.ratio(t.text, t.background);
            double onPanel = ThemeContrastReport.ratio(t.text, t.panel);
            double low = Math.min(onBackground, onPanel);
            if (low < worst) {
                worst = low;
                worstTheme = t.key() + " " + t.nameEn;
            }
            if (low < FLOOR) {
                allClear = false;
                System.out.printf(java.util.Locale.ROOT, "      %s %s: ink %.2f on wallpaper, %.2f on panel%n",
                        t.key(), t.nameEn, onBackground, onPanel);
            }
        }
        check("the catalogue carries 300 themes: " + themes, themes == 300);
        check("every theme's reading ink clears " + FLOOR + ":1 on its wallpaper and its panel (worst "
                + String.format(java.util.Locale.ROOT, "%.2f", worst) + " at " + worstTheme + ")", allClear);
        System.out.println(failures == 0 ? "ThemeContrastTest: all checks passed"
                : "ThemeContrastTest: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }
}
