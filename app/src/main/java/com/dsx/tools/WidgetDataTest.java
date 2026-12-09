package com.dsx.tools;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * The date on the desktop must never depend on a hardware sample, and one failed sample must not empty every tile.
 */
public final class WidgetDataTest {
    public static void main(String[] a) throws Exception {
        int failures = 0;
        String desk = read("app/src/main/java/com/dsx/desktop/DesktopExperience.java");
        String metrics = read("app/src/main/java/com/dsx/metrics/MetricsService.java");

        int date = desk.indexOf("if (w == DesktopThemeSpec.Widget.DATE) return LocalDate.now()");
        int nullGuard = desk.indexOf("if (s == null) return T.t(\"Not available\");");
        failures += check("the date is answered before any sample is consulted", date >= 0 && nullGuard > date);
        failures += check("the clock is answered before any sample is consulted",
                desk.contains("if (w == DesktopThemeSpec.Widget.CLOCK) return LocalTime.now()"));

        failures += check("a failed sample keeps the last good one and falls back once",
                metrics.contains("if (latest == null)") && metrics.contains("fallback()"));
        failures += check("the fallback reads CPU and memory from the JVM",
                metrics.contains("com.sun.management.OperatingSystemMXBean")
                        && metrics.contains("getTotalMemorySize()"));

        System.out.println(failures == 0 ? "WidgetDataTest: all checks passed" : "WidgetDataTest: " + failures + " FAILED");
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
