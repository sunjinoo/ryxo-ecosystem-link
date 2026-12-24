package com.dsx.sensors;

import java.util.HashMap;
import java.util.Map;

/**
 * Reads one row of PresentMon's CSV output. PresentMon is Intel's open-source frame capture tool (MIT): it traces
 * frame presentation through the operating system, so nothing is injected into the game.
 *
 * <p>Only the columns this build uses are looked up by name, and a row that does not carry them is ignored rather
 * than guessed at.
 */
public final class PresentMonCsv {

    private PresentMonCsv() { }

    /**
     * Which column the frame interval comes from in this capture: "msBetweenPresents", "msBetweenDisplayChange", or
     * null when the header carries neither.
     *
     * <p>It exists because the two timings are different measurements, and the page says which one a person is looking
     * at. Before this, the reader fell back silently and the source line named one column either way.
     */
    public static String timingColumn(String header) {
        if (header == null) return null;
        Map<String, Integer> columns = columns(header);
        if (column(columns, "msBetweenPresents") != null) return "msBetweenPresents";
        if (column(columns, "msBetweenDisplayChange") != null) return "msBetweenDisplayChange";
        return null;
    }

    /** The frame interval in milliseconds from one CSV row, or null when the row does not carry it. */
    public static Double frameIntervalMs(String header, String row) {
        if (header == null || row == null) return null;
        Map<String, Integer> columns = columns(header);
        Integer at = column(columns, "msBetweenPresents");
        if (at == null) at = column(columns, "msBetweenDisplayChange");
        if (at == null) return null;
        String[] parts = row.split(",");
        if (at >= parts.length) return null;
        try {
            double v = Double.parseDouble(parts[at].trim());
            return v > 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * The graphics runtime PresentMon reports for one row: "DXGI", "D3D9" or "Other".
     *
     * <p>The column is named Runtime in the 1.x CSV and PresentRuntime in the 2.x one, and both are read here. PresentMon
     * reports the runtime a frame was presented through, not a Direct3D feature level, so DXGI covers Direct3D 10,
     * 10.1, 11 and 12 together and cannot be narrowed from this column alone.
     */
    public static String presentRuntime(String header, String row) {
        if (header == null || row == null) return null;
        Map<String, Integer> columns = columns(header);
        Integer at = column(columns, "PresentRuntime");
        if (at == null) at = column(columns, "Runtime");
        if (at == null) return null;
        String[] parts = row.split(",");
        if (at >= parts.length) return null;
        String v = parts[at].trim();
        return v.isEmpty() ? null : v;
    }

    /** The process id PresentMon reports for a row, or 0 when the row does not carry one. */
    public static long processId(String header, String row) {
        if (header == null || row == null) return 0;
        Integer at = column(columns(header), "ProcessID");
        if (at == null) return 0;
        String[] parts = row.split(",");
        if (at >= parts.length) return 0;
        try {
            return Long.parseLong(parts[at].trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * One column's index, matched case-insensitively: PresentMon 1.x writes "msBetweenPresents" and 2.x writes
     * "MsBetweenPresents", and a reader tied to one spelling reads nothing at all from the other.
     */
    private static Integer column(Map<String, Integer> columns, String name) {
        Integer exact = columns.get(name);
        if (exact != null) return exact;
        for (Map.Entry<String, Integer> e : columns.entrySet()) {
            if (e.getKey().equalsIgnoreCase(name)) return e.getValue();
        }
        return null;
    }

    /** Column index by name, so a PresentMon version that adds a column does not break the reading. */
    public static Map<String, Integer> columns(String header) {
        Map<String, Integer> out = new HashMap<>();
        String[] parts = header.split(",");
        for (int i = 0; i < parts.length; i++) out.put(parts[i].trim(), i);
        return out;
    }

    /** True when this line looks like PresentMon's header rather than a frame row, in either spelling. */
    public static boolean isHeader(String line) {
        return line != null && line.toLowerCase(java.util.Locale.ROOT).contains("msbetweenpresents");
    }
}
