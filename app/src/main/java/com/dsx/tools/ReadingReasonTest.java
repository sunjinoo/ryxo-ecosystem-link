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
 * candidate's own sentence - and the first frame candidate is PresentMon. And the tile printed that sentence raw, so
 * an Arabic page carried an English cause inside an Arabic line.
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
        if (fps.reason.equals(Cause.WINDOWS_ONLY)) {
            failures.add("the frame-rate reason is about Windows on a machine that is not Windows");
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

        // The lint: no call site may hand a raw reason to a label again. ReadingLine is the only way a reading becomes
        // text on this page, and this fails the moment someone writes r.reason into setText or note() again.
        java.nio.file.Path page = java.nio.file.Path.of("app/src/main/java/com/dsx/ui/views/GamingView.java");
        if (java.nio.file.Files.isRegularFile(page)) {
            List<String> leaks = new ArrayList<>();
            int n = 0;
            for (String l : java.nio.file.Files.readAllLines(page)) {
                n++;
                if (l.trim().startsWith("//") || l.trim().startsWith("*")) continue;
                if (l.matches(".*(setText|note)\\(.*\\.reason.*")) leaks.add(n + ": " + l.trim());
            }
            for (String leak : leaks) System.out.println("FAIL  a raw reason is handed to a label at GamingView.java:" + leak);
            if (!leaks.isEmpty()) failures.add(leaks.size() + " call site(s) print a reading's reason without the table");
        }

        if (!failures.isEmpty()) {
            System.out.println("ReadingReasonTest: " + failures.size() + " failure(s)");
            for (String f : failures) System.out.println("  " + f);
            System.exit(1);
        }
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
