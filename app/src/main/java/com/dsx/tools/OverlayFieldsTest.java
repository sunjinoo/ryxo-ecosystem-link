package com.dsx.tools;

import com.dsx.hwmon.OverlayFields;
import com.dsx.sensors.Reading;

import java.util.List;

/**
 * Headless proof that a strip line carries its reason whole.
 *
 * <p>The defect this case exists for: the strip cut every reason at 60 characters and added "...", so a user read
 * "GPU temp  NOT SUPPORTED (no NVIDIA driver library is inst..." - a reason that stops mid-word, inside an unclosed
 * bracket. A reason that is not finished is not a reason. The strip now breaks the line at spaces inside the same
 * width, so the whole reason is on screen and nothing is dropped.
 */
public final class OverlayFieldsTest {

    private static int failures = 0;

    /** The real reason the graphics card path produces on a machine without the driver library. */
    private static final String LONG_REASON =
            "this build reads the graphics card through NVML, the library the graphics driver installs, and it is "
            + "not present here (looked for nvml.dll and libnvidia-ml.so)";

    public static void main(String[] args) {
        // ---- a long reason is shown whole, not cut mid-word inside an unclosed bracket
        Reading absent = Reading.unsupported("gpu.temp", "C", LONG_REASON);
        String line = OverlayFields.line(OverlayFields.byId("gpu.temp"), List.of(absent));
        failures += check("the line carries the whole reason", line.contains(LONG_REASON));
        failures += check("the line does not end in an ellipsis", !line.contains("..."));
        failures += check("the line closes its bracket", line.endsWith(")"));

        // ---- and it is broken into strip lines that fit the width the strip already had
        List<String> wrapped = OverlayFields.wrap(line, OverlayFields.LINE_CHARS);
        failures += check("a long line becomes more than one strip line", wrapped.size() > 1);
        boolean fits = true;
        for (String w : wrapped) {
            if (w.length() > OverlayFields.LINE_CHARS && w.contains(" ")) fits = false;
        }
        failures += check("no strip line is wider than the strip unless it is one long word", fits);
        boolean noEllipsis = true;
        for (String w : wrapped) if (w.contains("...")) noEllipsis = false;
        failures += check("no strip line invents an ellipsis", noEllipsis);
        // The label and the state word are separated by two spaces; wrapping collapses runs of spaces, so the
        // comparison is against the line with its runs collapsed, which is what a reader sees.
        String flat = line.replaceAll("\\s+", " ");
        boolean noLostCharacters = String.join(" ", wrapped).equals(flat);
        failures += check("wrapping loses nothing: the strip lines rejoin into the line", noLostCharacters);
        boolean noBrokenWords = true;
        for (String w : wrapped) {
            if (!flat.contains(w)) noBrokenWords = false;
        }
        failures += check("every strip line is a run of whole words from the line", noBrokenWords);

        // ---- a short reason is left exactly as it was, on one line
        Reading shortAbsent = Reading.unsupported("gpu.temp", "C", "no hwmon tree here");
        String shortLine = OverlayFields.line(OverlayFields.byId("gpu.temp"), List.of(shortAbsent));
        failures += check("a short reason stays on one strip line",
                OverlayFields.wrap(shortLine, OverlayFields.LINE_CHARS).size() == 1);
        failures += check("a short reason is not padded or cut",
                shortLine.equals("GPU temp  NOT SUPPORTED (no hwmon tree here)"));

        // ---- a metric that answers nothing at all still says so in words
        String none = OverlayFields.line(OverlayFields.byId("gpu.power"), List.of());
        failures += check("a field with no reading at all still prints a reason",
                none.startsWith("GPU power  UNAVAILABLE (") && none.endsWith(")"));

        // ---- the strip carries a reason read at a glance; the page carries the whole one
        String strip = OverlayFields.stripLine(OverlayFields.byId("gpu.temp"), List.of(absent));
        failures += check("the strip line fits the strip", strip.length() <= OverlayFields.LINE_CHARS);
        failures += check("the strip line names the state", strip.contains("NOT SUPPORTED"));
        failures += check("the strip line carries the field's short reason",
                strip.contains("no graphics driver interface"));
        failures += check("the strip line does not carry the whole multi-source reason",
                !strip.contains(LONG_REASON) && !strip.contains("nvml.dll"));
        failures += check("the whole reason is still what the page asks for", line.contains(LONG_REASON));
        String stripShort = OverlayFields.stripLine(OverlayFields.byId("gpu.temp"), List.of(shortAbsent));
        failures += check("a reason short enough to fit is shown on the strip as it is",
                stripShort.equals(shortLine));
        failures += check("the strip never invents an ellipsis", !strip.contains("..."));

        // ---- a measured value is still the label and the figure, with no state word
        Reading measured = Reading.measured("fps.current", 60, "fps", "presentmon msBetweenPresents");
        String measuredLine = OverlayFields.line(OverlayFields.byId("fps"), List.of(measured));
        failures += check("a measured field prints its figure", measuredLine.startsWith("FPS  ") && measuredLine.contains("60"));
        failures += check("a measured field does not claim a state", !measuredLine.contains("NOT SUPPORTED")
                && !measuredLine.contains("UNAVAILABLE"));
        String stripMeasured = OverlayFields.stripLine(OverlayFields.byId("fps"), List.of(measured));
        failures += check("a measured field reads the same on the strip and the page",
                stripMeasured.equals(measuredLine));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}
