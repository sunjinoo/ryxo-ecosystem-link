package com.dsx.tools;

import com.dsx.components.Editions;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Checks that a build names its own edition in the window title and the notification area.
 *
 * <p>The Windows runner found the tray title hardcoded as "Ryxo - Infinity Edition", so a Lite or Max build told the
 * user it was Infinity Edition. The format is checked for all three editions here, and the source is checked so the
 * literal cannot come back.
 */
public final class TrayTitleTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    /** The title the app builds, from the edition it is running as. */
    private static String titleFor(String editionId) {
        Editions.setActive(editionId);
        return "Ryxo - " + Editions.activeName() + " Edition";
    }

    public static void main(String[] a) throws Exception {
        String lite = titleFor("lite");
        String max = titleFor("max");
        String infinity = titleFor("infinity");

        check("a Lite build calls itself Lite: " + lite, lite.equals("Ryxo - Lite Edition"));
        check("a Max build calls itself Max: " + max, max.equals("Ryxo - Max Edition"));
        check("an Infinity build calls itself Infinity: " + infinity, infinity.equals("Ryxo - Infinity Edition"));

        check("no title names another edition",
                !lite.contains("Infinity") && !lite.contains("Max")
                        && !max.contains("Infinity") && !max.contains("Lite")
                        && !infinity.contains("Lite") && !infinity.contains("Max"));

        // The titles come from the running edition, not from a literal somebody typed.
        String app = Files.readString(Path.of("app/src/main/java/com/dsx/ui/DsxApp.java"));
        check("the tray title is built from the running edition through the table",
                app.contains("tray.install(com.dsx.i18n.T.fmt(\"Ryxo - {0} Edition\", com.dsx.components.Editions.activeName())"));
        // The window title now goes through the table so it is in the interface's language, and the edition is still a
        // value rather than a word: the check is that the title is built from the running edition and the version,
        // not that a particular concatenation appears in the source.
        check("the window title is built from the running edition through the table",
                app.contains("T.fmt(\"Ryxo - {0} Edition {1}\", com.dsx.components.Editions.activeName(), VERSION)"));
        check("the window title is re-applied when the language changes",
                app.contains("I18n.onChange(lang -> stage.setTitle(windowTitle()))"));
        check("no edition name is hardcoded in the window or the tray",
                !app.contains("\"Ryxo - Infinity Edition\"") && !app.contains("\"Ryxo - Lite Edition\"")
                        && !app.contains("\"Ryxo - Max Edition\""));

        System.out.println(failures == 0 ? "TrayTitleTest: all checks passed"
                : "TrayTitleTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }
}
