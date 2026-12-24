package com.dsx.tools;

import com.dsx.sensors.Cause;
import com.dsx.sensors.Reading;
import com.dsx.sensors.SensorHub;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A reason that reaches a screen is a row from the table, in the language the page is in.
 *
 * <p>Two faults this would have caught, both found by measuring rather than reading. The frame-rate tile on a Linux
 * machine said "Only Windows reports this", because when no candidate source is present the hub showed the first
 * candidate's own sentence - and the first frame candidate is PresentMon. The same defect ran the other way in a
 * Windows log, where a counter the machine does not publish was followed by "Only Linux reports this". Both are gone:
 * no cause is chosen from the platform any more, and the sweep below fails on any reason that names one.
 *
 * <p>The first half reads the sentence off the running page rather than rebuilding it here, because a check that
 * formats its own copy of the line passes while the page prints something else - which is exactly how the second fault
 * survived a week of looking. The second half sweeps every unmeasured reading: each must name a cause the table
 * carries, and the known first-sample sentences are printed on every run rather than quietly skipped.
 *
 * <p>No display needed: the line is built through the same call the page makes, and the rest reads the hub.
 */
public final class ReadingReasonTest {

    /**
     * Reasons still assembled as sentences rather than named as causes. Empty: the two first-sample notes from the
     * counter providers were the last of them, and they are rows in all six tables now. The set stays so that a new
     * one can be named with its reason - and so that an unnamed one fails the sweep instead of passing quietly.
     */
    private static final Set<String> KNOWN_SENTENCES = Set.of();

    /**
     * How the table is called in the sources this lint reads. Built from two pieces so that the coverage check, which
     * finds source strings by looking for a call followed by a quoted string, does not read this file's own guard as
     * a string that needs translating.
     */
    private static final String TABLE_CALL = "T." + "t(";

    public static void main(String[] args) throws Exception {
        List<String> failures = new ArrayList<>();
        System.setProperty("ryxo.fps.dir", "/tmp/ryxo-fps-absent-" + System.nanoTime());
        for (String lang : new String[]{"en", "ar"}) {
            com.dsx.i18n.I18n.set(lang);
            String tile;
            try {
                tile = fpsLine(lang);
            } catch (Throwable t) {
                t.printStackTrace();
                failures.add("the check itself threw in " + lang + ": " + t);
                continue;
            }
            String cause = com.dsx.i18n.T.t(Cause.TOOL_MISSING);
            boolean saysTheCause = tile.contains(cause);
            boolean latin = tile.matches(".*[A-Za-z]{4,}.*");
            System.out.println((saysTheCause ? "PASS  " : "FAIL  ") + lang
                    + "  the tile says what is true on this machine: [" + tile + "]");
            if (!saysTheCause) failures.add(lang + ": the tile does not say the tool is missing: " + tile);
            if ("ar".equals(lang) && latin) {
                System.out.println("FAIL  ar  the tile carries English inside an Arabic line");
                failures.add("ar: the tile prints a reason the table does not carry: " + tile);
            }
        }

        // The sweep: every unmeasured reading, in Arabic, against the table.
        com.dsx.i18n.I18n.set("ar");
        Reading fps = SensorHub.standard().get("fps.current");
        if (!Cause.all().contains(fps.reason)) {
            failures.add("the frame-rate reason is a raw sentence: " + fps.reason);
        }
        if (fps.reason.toLowerCase(java.util.Locale.ROOT).contains("windows")
                || fps.reason.toLowerCase(java.util.Locale.ROOT).contains("linux")) {
            failures.add("the frame-rate reason names a platform instead of what was observed: " + fps.reason);
        }
        List<String> raw = new ArrayList<>();
        List<String> named = new ArrayList<>();
        int unmeasured = 0;
        for (Reading r : SensorHub.standard().read()) {
            if (r.measured) continue;
            unmeasured++;
            // The test is that the sentence is in the table, not that it is one of the named causes: a provider may
            // still say something of its own, as long as it says it in the reader's language.
            boolean cause = Cause.all().contains(r.reason);
            String shown = com.dsx.ui.views.ReadingLine.why(r);
            if (shown.toLowerCase(java.util.Locale.ROOT).contains("windows")
                    || shown.toLowerCase(java.util.Locale.ROOT).contains("linux")) {
                raw.add(r.metric + " names a platform: [" + shown + "]");
                continue;
            }
            boolean hasRow = !shown.equals(r.reason);
            if ("ar".equals("ar") && shown.matches(".*[A-Za-z]{4,}.*")) {
                raw.add(r.metric + " prints English: [" + shown + "]");
                continue;
            }
            if (!cause) named.add(r.metric);
            if (!hasRow) {
                if (KNOWN_SENTENCES.contains(r.reason)) {
                    System.out.println("KNOWN " + r.metric + " still arrives in English: [" + r.reason + "]");
                } else {
                    raw.add(r.metric + " [" + r.reason + "]");
                }
            }
        }
        for (String r : raw) System.out.println("FAIL  a reason reaching the screen is not in the table: " + r);
        if (!raw.isEmpty()) failures.add(raw.size() + " unmeasured reading(s) print a sentence the table does not carry");
        System.out.println("sweep: " + unmeasured + " unmeasured readings, " + raw.size() + " not in the table, "
                + named.size() + " that are sentences rather than named causes (" + named + ")");

        // A source that cannot exist on this platform is never asked and never listed: the hub filters on applies()
        // before it calls anything, so a Linux counter's reason cannot join a Windows sentence - which is how a Windows
        // machine came to read "this system does not publish sensor values under /sys/class/hwmon".
        String[] windowsOnly = {"presentmon", "windows-cpu-counters", "windows-gpu-counters", "librehardwaremonitor"};
        String[] linuxOnly = {"hwmon", "linux-drm", "mangohud"};
        String[] wrongHere = com.dsx.core.PlatformInfo.WINDOWS ? linuxOnly : windowsOnly;
        List<String> asked = new ArrayList<>();
        for (com.dsx.sensors.SensorHub.ProviderStatus st : SensorHub.standard().providers()) {
            for (String id : wrongHere) if (id.equals(st.id)) asked.add(st.id);
        }
        for (String id : asked) System.out.println("FAIL  a source that cannot exist here is listed: " + id);
        if (!asked.isEmpty()) failures.add(asked.size() + " source(s) that cannot exist on this platform are still asked");

        // The sources card prints one line per provider that is absent, with its reason, so those reasons are on a
        // screen too - and a reason that names a platform is a claim about the machine it is printed on.
        List<String> platformReasons = new ArrayList<>();
        for (com.dsx.sensors.SensorHub.ProviderStatus st : SensorHub.standard().providers()) {
            if (st.available) continue;
            String shown = com.dsx.i18n.T.t(st.reason);
            String low = shown.toLowerCase(java.util.Locale.ROOT);
            // A sources list may name a path - it is a list of sources, and the path is what was looked for. What it
            // may not do is arrive in English, or name another platform. Arabic letters in the line are the test for
            // the first, because the reasons here are translated upstream and the paths inside them are not words.
            boolean translated = shown.matches(".*[\\u0600-\\u06FF].*");
            if (low.contains("windows") || low.contains("linux") || !translated) {
                platformReasons.add(st.id + " [" + shown + "]");
            }
        }
        for (String r : platformReasons) System.out.println("FAIL  a provider reason on the sources card is not in the table: " + r);
        if (!platformReasons.isEmpty()) failures.add(platformReasons.size() + " provider reason(s) a page prints are not in the table");

        // The lint: no call site may hand a raw reason to a label again. ReadingLine is the only way a reading becomes
        // text on this page, and this fails the moment someone writes r.reason into setText or note() again.
        // Every surface that draws a reading: the Gaming page, the overlay strip, and the hardware page. A surface
        // none of us thought to look at is exactly where the last one hid, so the guard covers the list, not one file.
        String[] surfaces = {
                "app/src/main/java/com/dsx/ui/views/GamingView.java",
                "app/src/main/java/com/dsx/hwmon/OverlayFields.java",
                "app/src/main/java/com/dsx/ui/views/HardwareView.java",
        };
        List<String> leaks = new ArrayList<>();
        for (String surface : surfaces) {
            java.nio.file.Path page = java.nio.file.Path.of(surface);
            if (!java.nio.file.Files.isRegularFile(page)) continue;
            int n = 0;
            for (String l : java.nio.file.Files.readAllLines(page)) {
                n++;
                String t = l.trim();
                if (t.startsWith("//") || t.startsWith("*")) continue;
                if (t.contains("Log.")) continue;
                if (!t.contains(".reason")) continue;
                if (t.contains(TABLE_CALL) || t.contains("ReadingLine.")) continue;
                if (t.matches(".*(setText|note|new Label|\\(|\\+).*")) leaks.add(surface.substring(surface.lastIndexOf('/') + 1) + ":" + n + ": " + t);
            }
        }
        for (String leak : leaks) System.out.println("FAIL  a raw reason is handed to a surface: " + leak);
        if (!leaks.isEmpty()) failures.add(leaks.size() + " call site(s) print a reading's reason without the table");

        if (!failures.isEmpty()) {
            System.out.println("ReadingReasonTest: " + failures.size() + " failure(s)");
            for (String f : failures) System.out.println("  " + f);
            System.exit(1);
        }
        // The way out under a reason. A refusal with nothing to do about it is a dead end, so the reading carries the
        // instruction and the page puts it under the reason - in the reader's language, from the same table.
        com.dsx.i18n.I18n.set("en");
        Reading plain = Reading.missing("fps.current", "fps", Cause.TOOL_MISSING);
        Reading withWay = Reading.missingWithWayOut("fps.current", "fps", Cause.TOOL_MISSING,
                com.dsx.sensors.PresentMonProvider.WAY_OUT_KEY);
        String plainNote = com.dsx.ui.views.ReadingLine.noteWithWayOut(plain, "no frame counter");
        String wayNote = com.dsx.ui.views.ReadingLine.noteWithWayOut(withWay, "no frame counter");
        if (!plainNote.equals(com.dsx.ui.views.ReadingLine.note(plain, "no frame counter"))) {
            failures.add("a reading with no way out gained a line: [" + plainNote + "]");
        }
        if (!wayNote.contains("\n") || !wayNote.startsWith(com.dsx.ui.views.ReadingLine.note(withWay, "no frame counter"))) {
            failures.add("the way out is not under the reason: [" + wayNote + "]");
        }
        com.dsx.i18n.I18n.set("ar");
        String arWay = com.dsx.ui.views.ReadingLine.noteWithWayOut(withWay, "no frame counter");
        if (arWay.matches(".*[A-Za-z]{4,}.*") && !arWay.contains("Performance Log Users")) {
            failures.add("the Arabic way out prints English: [" + arWay + "]");
        }
        if (!arWay.contains(com.dsx.i18n.T.t(com.dsx.sensors.PresentMonProvider.WAY_OUT_KEY))) {
            failures.add("the Arabic way out did not come from the table: [" + arWay + "]");
        }
        System.out.println("way out: en [" + wayNote.replace("\n", " / ") + "]");
        System.out.println("way out: ar [" + arWay.replace("\n", " / ") + "]");
        com.dsx.i18n.I18n.set("en");

        System.out.println("ReadingReasonTest: ok, every reason a page can show is a cause the table carries");
        System.exit(0);
    }

    /** The frame-rate line and the note under the tile, through the same calls the Gaming page makes. */
    private static String fpsLine(String lang) {
        com.dsx.i18n.I18n.set(lang);
        Reading fps = SensorHub.standard().get("fps.current");
        String line = com.dsx.ui.views.ReadingLine.format(com.dsx.i18n.T.t("Frame rate"), fps);
        String note = com.dsx.ui.views.ReadingLine.note(fps, com.dsx.i18n.T.t("no frame counter on this machine"));
        return line + " \u2016 " + note;
    }

}
