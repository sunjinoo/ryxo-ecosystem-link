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

    /** The frame interval in milliseconds from one CSV row, or null when the row does not carry it. */
    public static Double frameIntervalMs(String header, String row) {
        if (header == null || row == null) return null;
        Map<String, Integer> columns = columns(header);
        Integer at = columns.get("msBetweenPresents");
        if (at == null) at = columns.get("msBetweenDisplayChange");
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

    /** Column index by name, so a PresentMon version that adds a column does not break the reading. */
    public static Map<String, Integer> columns(String header) {
        Map<String, Integer> out = new HashMap<>();
        String[] parts = header.split(",");
        for (int i = 0; i < parts.length; i++) out.put(parts[i].trim(), i);
        return out;
    }

    /** True when this line looks like PresentMon's header rather than a frame row. */
    public static boolean isHeader(String line) {
        return line != null && line.contains("msBetweenPresents");
    }
}
