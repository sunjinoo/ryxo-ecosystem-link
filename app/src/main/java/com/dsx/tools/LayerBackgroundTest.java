package com.dsx.tools;

import com.dsx.desktop.DesktopSurface;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * The layer painted no background on a real Windows install: the theme background was read from a folder beside the
 * app that no package creates, while the images ship inside the jar. This holds the packaged path to account.
 */
public final class LayerBackgroundTest {
    public static void main(String[] a) throws Exception {
        int failures = 0;
        String src = read("app/src/main/java/com/dsx/desktop/DesktopSurface.java");

        failures += check("the theme background is read from inside the package as well as from disk",
                src.contains("getResourceAsStream(\"/backgrounds/\""));
        failures += check("a missing folder no longer means no background",
                src.indexOf("getResourceAsStream(\"/backgrounds/\"") > src.indexOf("if (Files.isRegularFile(p)) return new Image("));

        int found = 0;
        for (String id : new String[]{"01", "02", "03", "05"}) {
            if (DesktopSurface.class.getResource("/backgrounds/" + id + ".jpg") != null) found++;
        }
        failures += check("the packaged jar carries the theme backgrounds where the loader looks", found == 4);
        // The background belongs to the desktop theme, and the setting is the truth: the app's own theme engine only
        // holds the desktop theme once the Desktop page has been opened, so a start on the dashboard had no name to
        // look up and the layer painted nothing.
        failures += check("the background is chosen by the desktop theme setting, not by the app's skin",
                src.contains("ctx.settings.getString(\"desktop.experience.theme\", \"\")"));

        System.out.println(failures == 0 ? "LayerBackgroundTest: all checks passed" : "LayerBackgroundTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }

    private static String read(String rel) throws Exception {
        Path p = Paths.get(rel);
        if (!Files.exists(p)) p = Paths.get("..").resolve(rel);
        return Files.readString(p);
    }
}
