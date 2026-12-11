package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.DesktopThemes;
import com.dsx.i18n.I18n;
import com.dsx.widgets.ThemeWidgets;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Hiding a themed widget used to be the only control that could bring it back.
 *
 * <p>The menu removed the card, saved the flag, and printed that the widget stayed in the Widget Studio - which lists
 * this app's widget records and cannot see a themed widget at all. So the way back was gone with the card. The studio's
 * header now offers it, and this test asks the rule behind it the questions that matter: does the count match what is
 * hidden, does restoring clear the flag rather than only redrawing, does it stay per theme, and does it say plainly
 * when there was nothing to bring back.
 */
public final class ThemeWidgetsTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) { check(what, ok, null); }

    private static void check(String what, boolean ok, String detail) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what + (ok || detail == null ? "" : "  [" + detail + "]"));
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-theme-widgets");
        Settings settings = new Settings(dir.resolve("settings.json"));
        DesktopThemeSpec theme = DesktopThemes.specFor("");
        check("a desktop theme this build carries was found", theme != null && !theme.widgets.isEmpty(),
                theme == null ? "no theme" : theme.widgets.size() + " widgets");

        check("nothing is hidden on a fresh profile", ThemeWidgets.count(settings, theme) == 0,
                ThemeWidgets.count(settings, theme) + " hidden");

        DesktopThemeSpec.Widget first = theme.widgets.get(0);
        String said = ThemeWidgets.hide(settings, theme, first);
        check("hiding one says so: " + said, said.contains(first.name()));
        check("and the count follows", ThemeWidgets.count(settings, theme) == 1,
                ThemeWidgets.count(settings, theme) + " hidden");
        // Read back through a fresh Settings over the same file: the flag has to be on disk, because a value that
        // only lives in memory comes back shown on the next launch - the defect wearing a different coat.
        Settings afterHide = new Settings(dir.resolve("settings.json"));
        afterHide.load();
        check("the flag is in the settings file, not only in memory",
                "true".equals(afterHide.getString(ThemeWidgets.key(theme.number, first) + ".hidden", "false")),
                afterHide.getString(ThemeWidgets.key(theme.number, first) + ".hidden", "unset"));

        DesktopThemeSpec.Widget second = theme.widgets.size() > 1 ? theme.widgets.get(1) : first;
        if (second != first) ThemeWidgets.hide(settings, theme, second);
        List<DesktopThemeSpec.Widget> hidden = ThemeWidgets.hidden(settings, theme);
        check("both hidden widgets are listed", hidden.size() == (second == first ? 1 : 2), hidden.size() + " listed");

        // Restoring has to clear the flag, not only redraw: a settings file that still says hidden comes back hidden on
        // the next launch, which is the defect wearing a different coat.
        String restored = ThemeWidgets.restoreAll(settings, theme);
        check("restoring says what it brought back: " + restored, restored.contains("widget"));
        check("the count is back to zero", ThemeWidgets.count(settings, theme) == 0,
                ThemeWidgets.count(settings, theme) + " still hidden");
        Settings reloaded = new Settings(dir.resolve("settings.json"));
        reloaded.load();
        check("the flag is cleared on disk, so it stays brought back after a restart",
                !"true".equals(reloaded.getString(ThemeWidgets.key(theme.number, first) + ".hidden", "false")),
                reloaded.getString(ThemeWidgets.key(theme.number, first) + ".hidden", "unset"));

        String again = ThemeWidgets.restoreAll(settings, theme);
        check("bringing back nothing says so instead of claiming it did something: " + again,
                again.toLowerCase().contains("nothing"));

        // Per theme: hiding a widget on this theme must not hide it on another, and restoring on one must not touch
        // the other. The desktop saves these per theme because a widget sits elsewhere on each.
        DesktopThemeSpec other = null;
        for (DesktopThemeSpec candidate : DesktopThemes.ALL) {
            if (candidate != null && candidate.number != theme.number) { other = candidate; break; }
        }
        if (other != null) {
            ThemeWidgets.hide(settings, theme, first);
            check("a widget hidden on one theme is not hidden on another", ThemeWidgets.count(settings, other) == 0,
                    ThemeWidgets.count(settings, other) + " hidden there");
            ThemeWidgets.restoreAll(settings, other);
            check("restoring the other theme leaves this one's hidden widget alone",
                    ThemeWidgets.count(settings, theme) == 1, ThemeWidgets.count(settings, theme) + " hidden here");
            ThemeWidgets.restoreAll(settings, theme);
        } else {
            System.out.println("SKIP  this build carries one desktop theme, so the per-theme question cannot be asked");
        }

        // The words go through the translation table like every other sentence in the studio.
        String before = I18n.code();
        I18n.set("en");
        ThemeWidgets.hide(settings, theme, first);
        String english = ThemeWidgets.restoreAll(settings, theme);
        ThemeWidgets.hide(settings, theme, first);
        I18n.set("ar");
        String arabic = ThemeWidgets.restoreAll(settings, theme);
        I18n.set(before);
        boolean hasArabic = false;
        for (int i = 0; i < arabic.length(); i++) {
            char c = arabic.charAt(i);
            if (c >= '\u0600' && c <= '\u06FF') hasArabic = true;
        }
        check("the answer is translated in an Arabic session: " + arabic,
                !english.equals(arabic) && hasArabic, "English came back: " + english);

        System.out.println();
        if (failures > 0) {
            System.out.println("THEME WIDGETS: " + failures + " check(s) failed");
            System.exit(1);
        }
        System.out.println("THEME WIDGETS: the way back is in the studio, per theme, and it clears the flag it reads");
    }
}
