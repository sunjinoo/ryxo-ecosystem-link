package com.dsx.ui;

import com.dsx.core.Log;
import com.dsx.i18n.I18n;
import javafx.scene.text.Font;

import java.io.InputStream;

/**
 * The Arabic interface face, loaded from the package instead of hoped for on the machine.
 *
 * <p>The interface asked for "Segoe UI" everywhere, which has no Arabic of its own: Windows then falls back to whatever
 * Arabic face it happens to have, so the Arabic interface looked like a system dialog with the product's colours on it,
 * and on a machine with no Arabic font installed it looked broken. A typeface is part of a product's identity, and the
 * publisher said the Arabic was not good enough, so the face now ships with the application.
 *
 * <p>IBM Plex Sans Arabic, under the SIL Open Font License 1.1, which allows redistribution inside a product. Its name
 * is the family the stylesheet asks for, and {@link #available()} answers whether the load actually worked, so a build
 * where the files are missing says so in the log and falls back to the old family instead of drawing nothing.
 */
public final class Fonts {

    /** The family name inside the two shipped files. */
    public static final String ARABIC_FAMILY = "IBM Plex Sans Arabic";

    /** The family the interface used before, and the one it falls back to. */
    public static final String FALLBACK_FAMILY = "Segoe UI";

    private static Boolean loaded;

    private Fonts() { }

    /** Loads the shipped faces once. Safe to call from anywhere: the second call is a no-op. */
    public static synchronized boolean load() {
        if (loaded != null) return loaded;
        boolean ok = false;
        for (String file : new String[]{"/fonts/IBMPlexSansArabic-Regular.ttf", "/fonts/IBMPlexSansArabic-SemiBold.ttf"}) {
            try (InputStream in = Fonts.class.getResourceAsStream(file)) {
                if (in == null) {
                    Log.warn("Arabic face missing from the package: " + file);
                    continue;
                }
                Font f = Font.loadFont(in, 13);
                if (f != null && f.getFamily() != null) ok = true;
                else Log.warn("Arabic face did not load: " + file);
            } catch (Throwable t) {
                Log.warn("Arabic face could not be read (" + file + "): " + Log.describe(t));
            }
        }
        loaded = ok;
        Log.info("Arabic interface face: " + (ok ? ARABIC_FAMILY + " loaded from the package" : "not loaded; the interface keeps " + FALLBACK_FAMILY));
        return ok;
    }

    /** Whether the shipped Arabic face is there to use. */
    public static boolean available() {
        return load();
    }

    /**
     * The family the interface should draw in for the language it is showing: the shipped Arabic face in Arabic, and
     * whatever the theme names everywhere else. A theme that names its own family keeps it - this only replaces the
     * default, so a person who chose a font is not overruled by their language.
     */
    public static String familyFor(String themeFamily) {
        boolean isDefault = themeFamily == null || themeFamily.isBlank() || FALLBACK_FAMILY.equals(themeFamily);
        if (isDefault && I18n.rtl() && available()) return ARABIC_FAMILY;
        return themeFamily == null || themeFamily.isBlank() ? FALLBACK_FAMILY : themeFamily;
    }
}
