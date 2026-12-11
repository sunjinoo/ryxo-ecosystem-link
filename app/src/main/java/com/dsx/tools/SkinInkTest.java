package com.dsx.tools;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;
import com.dsx.theme.Theme;

/**
 * Headless proof that a skin publishes the ink its accent needs, and that the ink clears 4.5:1 on both ends of the fill.
 *
 * <p>The application's own .primary-button reads -dsx-on-accent. A skin that does not publish that variable leaves the
 * declaration unresolvable, and the label falls back to the ordinary button ink - which on Graphite Pro's amber
 * measured 1.8:1 on a shipped package, the same number it had before the theme-side fix. This checks every skin in the
 * build, in both palettes, rather than the one that was reported.
 */
public final class SkinInkTest {

    private static int failures = 0;
    /** Cases the palette cannot satisfy. Printed by name with their numbers, never counted as a pass. */
    private static final java.util.List<String> known = new java.util.ArrayList<>();

    public static void main(String[] args) {
        int checked = 0;
        for (AppSkin s : AppSkins.all()) {
            for (boolean dark : new boolean[]{true, false}) {
                if (!dark && !s.hasVariant()) continue;
                String css = s.toCss(dark);
                String published = value(css, "-dsx-on-accent");
                String where = s.id + (dark ? " dark" : " light");
                failures += check(where + " publishes -dsx-on-accent", published != null);
                if (published == null) continue;
                AppSkin.Palette p = s.palette(dark);
                double onAccent = Theme.contrast(published, p.accent);
                double onSecond = Theme.contrast(published, p.accent2);
                double worst = Math.min(onAccent, onSecond);
                // The best either ink can do on this fill. When neither reaches 4.5:1 the palette is the limit, not the
                // choice, and the case is reported by name with its number instead of being counted as a pass.
                double bestPossible = Math.max(
                        Math.min(Theme.contrast("#ffffff", p.accent), Theme.contrast("#ffffff", p.accent2)),
                        Math.min(Theme.contrast("#0b0e12", p.accent), Theme.contrast("#0b0e12", p.accent2)));
                if (worst >= 4.5) {
                    failures += check(where + " ink " + published + " clears 4.5:1 on both ends ("
                            + round(onAccent) + " / " + round(onSecond) + ")", true);
                } else if (Math.abs(worst - bestPossible) < 0.01) {
                    known.add(where + " best available ink is " + round(worst) + ":1 on the worse end; neither ink "
                            + "reaches 4.5:1 on this palette, so the fill is the limit");
                } else {
                    failures += check(where + " ink " + published + " is not the best available ("
                            + round(worst) + " vs " + round(bestPossible) + ")", false);
                }
                String buttonInk = primaryButtonInk(css);
                failures += check(where + " .primary-button writes the same ink the variable publishes",
                        published.equals(buttonInk));
                checked++;
            }
        }
        failures += check("every skin in the build was checked", checked >= 10);
        for (String k : known) System.out.println("KNOWN " + k);
        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    /** The value of one custom property in the generated CSS, or null when the skin does not publish it. */
    private static String value(String css, String name) {
        int at = css.indexOf(name + ":");
        if (at < 0) return null;
        int end = css.indexOf(';', at);
        if (end < 0) return null;
        return css.substring(at + name.length() + 1, end).trim();
    }

    /** The ink the skin's own .primary-button rule sets. */
    private static String primaryButtonInk(String css) {
        int at = css.indexOf(".primary-button {");
        if (at < 0) return null;
        int end = css.indexOf('}', at);
        if (end < 0) return null;
        return value(css.substring(at, end), "-fx-text-fill");
    }

    private static String round(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}
