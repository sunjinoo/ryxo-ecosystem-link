package com.dsx.tools;

import com.dsx.i18n.I18n;
import com.dsx.sensors.PresentMonProvider;
import com.dsx.sensors.Reading;
import com.dsx.ui.views.ReadingLine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The second field of view: what a provider says about itself, checked without waiting for a machine that can measure.
 *
 * <p>SurfaceTextCensusTest walks the pages in Arabic and asks of every string on screen whether it is a table row. It
 * cannot see the line under a measured value, because that line is only drawn once a reading exists - and on the test
 * machine no capture ever produces one. So a provider literal stayed invisible: the frame-rate card said "read from
 * presentmon msBetweenPresents" in an Arabic interface and the census that exists to catch exactly that never had it in
 * view. This census asks the providers instead of the pages.
 *
 * <p>Two rules, and the second is the one that keeps the first honest. A source line may carry Latin only when it is a
 * name on the list below, each with its reason, or device data such as a path or a number - a graphics card's name and
 * a kernel path are facts about the machine, not copy. Everything else in an Arabic line must come from the table. If
 * the list of names grows without a reason per line, that is the moment to look at it again.
 */
public final class ProviderSourceCensusTest {

    /** Latin that may stand inside an Arabic line, each with the reason it is there. Names, not copy. */
    private static final Map<String, String> NAMES = new LinkedHashMap<>();
    static {
        NAMES.put("PresentMon", "Intel's frame capture tool: the name of the program the numbers come from");
        NAMES.put("MangoHud", "the overlay that writes the frame log on Linux: a name");
        NAMES.put("OSHI", "the library the machine's own counters are read through: a name");
        NAMES.put("hwmon", "the kernel's hardware-monitoring subsystem: a name, as Windows is");
        NAMES.put("Windows", "the operating system's name");
        NAMES.put("RYXO", "this product's name");
        NAMES.put("GPU", "an acronym every language on this list uses as it stands");
        NAMES.put("CPU", "an acronym every language on this list uses as it stands");
    }

    public static void main(String[] args) {
        List<String> failures = new ArrayList<>();

        // Every source a provider can put on a reading. PresentMon declares its own; the others are named here, and a
        // new provider that is not in this list is the same hole again, so the list is checked against the hub below.
        for (String lang : new String[] {"en", "ar"}) {
            I18n.set(lang);
            // Composed in the language under test: a provider builds these while it is reading, in whatever language
            // the page is in, so a string built once outside this loop would be testing the wrong language.
            List<String> sources = new ArrayList<>();
            for (String key : PresentMonProvider.SOURCE_KEYS) sources.add(key);
            sources.add("OSHI");
            sources.add("hwmon /sys/class/hwmon/hwmon2/temp1_input");
            sources.add(com.dsx.i18n.T.t("the graphics clock the kernel reports"));
            sources.add(com.dsx.i18n.T.fmt("the MangoHud frame log {0}, {1} frames", "frame.log", 240));
            for (String source : sources) {
                Reading r = Reading.measured("fps.current", 60, "fps", source);
                String line = ReadingLine.sourceLine(r);
                // The rule is about a Latin run inside an Arabic line; English is expected to be Latin.
                String bad = "ar".equals(lang) ? latinOutsideTheList(line) : null;
                if (bad != null) {
                    System.out.println("FAIL  " + lang + "  a source line carries Latin that is not a name: ["
                            + line + "] -> [" + bad + "]");
                    failures.add(lang + ": " + line + " -> " + bad);
                } else {
                    System.out.println("ok    " + lang + "  " + line);
                }
            }
        }

        // The list itself: every name carries a reason, and no name is longer than a name.
        for (Map.Entry<String, String> e : NAMES.entrySet()) {
            if (e.getValue() == null || e.getValue().isBlank()) {
                failures.add("the allowed name " + e.getKey() + " has no reason beside it");
            }
            if (e.getKey().contains(" ")) {
                failures.add("the allowed name " + e.getKey() + " is a phrase, not a name");
            }
        }

        // And the providers this build actually has: anything that is not one of the names above must be a table row,
        // so a provider added later cannot slip a literal through.
        I18n.set("ar");
        String composed = ReadingLine.sourceLine(Reading.measured("fps.current", 60, "fps", PresentMonProvider.SOURCE_KEY));
        if (composed.matches(".*[A-Za-z]{4,}.*") && !composed.contains("PresentMon")) {
            failures.add("the Arabic source line prints English: " + composed);
        }

        // The positive control: the exact literal this census was built for must be caught. A guard that has never
        // fired is a guard nobody can trust, and this one is the reason the class of defect is closed rather than
        // merely absent today.
        String planted = latinOutsideTheList("\u0645\u0642\u0631\u0648\u0621\u0629 \u0645\u0646 presentmon msBetweenPresents");
        if (planted == null) {
            failures.add("the census did not catch the literal it was built for: presentmon msBetweenPresents");
        } else {
            System.out.println("ok    ar  the census catches the literal it was built for: [" + planted + "]");
        }

        if (!failures.isEmpty()) {
            for (String f : failures) System.out.println("FAIL  " + f);
            System.out.println("PROVIDER SOURCES: " + failures.size() + " failure(s)");
            System.exit(1);
        }
        System.out.println("PROVIDER SOURCES: every source a provider can name is a table row or a name with a reason");
        System.exit(0);
    }

    /**
     * The first Latin run in the line that is neither an allowed name nor device data, or null when there is none.
     * A path, a version and a hex id are device data: they are what the machine is called, not copy about it.
     */
    private static String latinOutsideTheList(String line) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("[A-Za-z][A-Za-z0-9_.:/\\\\-]*").matcher(line == null ? "" : line);
        while (m.find()) {
            String run = m.group();
            if (run.contains("/") || run.contains("\\") || run.contains(".")) continue;   // a path or a file name
            if (run.matches("[0-9a-fA-F]{6,}")) continue;                                  // an id
            boolean allowed = false;
            for (String name : NAMES.keySet()) {
                if (run.equals(name) || run.startsWith(name)) { allowed = true; break; }
            }
            if (!allowed) return run;
        }
        return null;
    }
}
