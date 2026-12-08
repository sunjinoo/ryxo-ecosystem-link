package com.dsx.tools;

import com.dsx.desktop.ClockOutlines;
import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.DesktopThemes;

import java.io.File;
import java.io.PrintWriter;
import java.util.Locale;

/**
 * Computes the WCAG contrast of every theme's own colours: the reading ink on the wallpaper, the reading ink on the
 * widget panel, and the accent on both. This is the palette pass, not the rendered-pixel gate: it finds the themes
 * that cannot possibly clear the floor before anything is drawn.
 */
public final class ThemeContrastReport {

    static double channel(double c) {
        c /= 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    static double[] rgb(String hex) {
        String h = hex == null ? "000000" : hex.replace("#", "").trim();
        if (h.length() == 8) h = h.substring(0, 6);
        if (h.length() != 6) return new double[]{0, 0, 0};
        return new double[]{Integer.parseInt(h.substring(0, 2), 16),
                Integer.parseInt(h.substring(2, 4), 16), Integer.parseInt(h.substring(4, 6), 16)};
    }

    /** WCAG relative luminance and contrast ratio, the same arithmetic the rendered-pixel gate uses. */
    public static double luminance(String hex) {
        double[] c = rgb(hex);
        return 0.2126 * channel(c[0]) + 0.7152 * channel(c[1]) + 0.0722 * channel(c[2]);
    }

    public static double ratio(String a, String b) {
        double la = luminance(a), lb = luminance(b);
        double hi = Math.max(la, lb), lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "/tmp/theme-contrast.tsv";
        try (PrintWriter w = new PrintWriter(new File(out), "UTF-8")) {
            w.println("key\tname\tcategory\tface\ttext_on_bg\ttext_on_panel\taccent_on_bg\taccent_on_panel\tworst\tworst_pair");
            for (DesktopThemeSpec t : DesktopThemes.ALL) {
                double textBg = ratio(t.text, t.background);
                double textPanel = ratio(t.text, t.panel);
                double accentBg = ratio(t.accent, t.background);
                double accentPanel = ratio(t.accent, t.panel);
                double worst = Math.min(Math.min(textBg, textPanel), Math.min(accentBg, accentPanel));
                String pair = worst == textBg ? "text/background"
                        : worst == textPanel ? "text/panel"
                        : worst == accentBg ? "accent/background" : "accent/panel";
                w.printf(Locale.ROOT, "%s\t%s\t%s\t%s\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%s%n",
                        t.key(), t.nameEn, t.category, ClockOutlines.faceOf(t).label,
                        textBg, textPanel, accentBg, accentPanel, worst, pair);
            }
        }
        System.out.println("written " + out);
    }
}
