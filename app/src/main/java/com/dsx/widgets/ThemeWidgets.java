package com.dsx.widgets;

import com.dsx.core.Settings;
import com.dsx.desktop.DesktopThemeSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * The themed widgets on the real desktop, and the way back from hiding one.
 *
 * <p>Hiding a themed widget from its own menu removes the card and saves a flag, and the message it printed said the
 * widget "stays in the Widget Studio". That was not true: the studio lists this app's widget records, and a themed
 * widget is a different thing, drawn by the desktop layer from the theme's own spec. So the only control that could
 * hide one was also the only control that could bring it back, and it was gone with the card. This class is the rule
 * behind both directions, kept away from the window so it can be checked without one, and the studio's header reads
 * its count and calls its restore.
 *
 * <p>The flag is per theme, because the same widget sits in a different place on each theme and hiding it on one says
 * nothing about the others. That is why nothing here is global: restoring is a question about one theme's widgets.
 */
public final class ThemeWidgets {

    private ThemeWidgets() {
    }

    /** Where one themed widget's state lives: per theme, so a widget can be hidden on one and shown on another. */
    public static String key(int themeNumber, DesktopThemeSpec.Widget w) {
        return "desktop.widget." + themeNumber + "." + (w == null ? "" : w.name());
    }

    /** The widgets on this theme that are hidden right now, in the theme's own order. */
    public static List<DesktopThemeSpec.Widget> hidden(Settings settings, DesktopThemeSpec spec) {
        List<DesktopThemeSpec.Widget> out = new ArrayList<>();
        if (settings == null || spec == null) return out;
        for (DesktopThemeSpec.Widget w : spec.widgets) {
            if ("true".equals(settings.getString(key(spec.number, w) + ".hidden", "false"))) out.add(w);
        }
        return out;
    }

    /** Hides one widget on this theme and saves it. The caller removes the card; this only records the decision. */
    public static String hide(Settings settings, DesktopThemeSpec spec, DesktopThemeSpec.Widget w) {
        if (settings == null || spec == null || w == null) return com.dsx.i18n.T.t("Nothing hidden: no widget was chosen.");
        settings.set(key(spec.number, w) + ".hidden", "true");
        settings.save();
        return com.dsx.i18n.T.fmt("{0} is hidden on this theme. It can be brought back from the Widget Studio.",
                w.name());
    }

    /**
     * Brings back every hidden widget on this theme. All of them, in one action: the person hid them one at a time and
     * the only way to tell which one they want is to see them again, and hiding one again is the control they already
     * used. Answers in words, and says nothing was hidden when nothing was.
     */
    public static String restoreAll(Settings settings, DesktopThemeSpec spec) {
        List<DesktopThemeSpec.Widget> hidden = hidden(settings, spec);
        if (hidden.isEmpty()) return com.dsx.i18n.T.t("Nothing to bring back: no widget is hidden on this theme.");
        for (DesktopThemeSpec.Widget w : hidden) settings.set(key(spec.number, w) + ".hidden", "false");
        settings.save();
        return hidden.size() == 1
                ? com.dsx.i18n.T.t("Brought back the one widget hidden on this theme.")
                : com.dsx.i18n.T.fmt("Brought back all {0} widgets hidden on this theme.", hidden.size());
    }

    /** How many the studio's header offers to bring back. Zero disables the control. */
    public static int count(Settings settings, DesktopThemeSpec spec) {
        return hidden(settings, spec).size();
    }
}
