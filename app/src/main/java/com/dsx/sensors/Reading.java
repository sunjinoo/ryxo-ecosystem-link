package com.dsx.sensors;

/**
 * One answer for one metric: either a measured value with the place it was read from, or a plain statement that
 * this machine does not expose it and why. There is no third state, no zero standing in for unknown, and no dash
 * that reads like a number.
 */
public final class Reading {

    public final String metric;
    public final boolean measured;
    /** The measured number. Meaningless unless measured is true. */
    public final double value;
    /** A measured value that is not a number, such as a device name. Null for numeric metrics. */
    public final String text;
    public final String unit;
    /** Where the number came from: a provider id plus the file, DLL call or sensor name behind it. */
    public final String source;
    /** Why it is not measured. Empty when it is. */
    public final String reason;

    private Reading(String metric, boolean measured, double value, String text, String unit, String source, String reason) {
        this.metric = metric;
        this.measured = measured;
        this.value = value;
        this.text = text;
        this.unit = unit;
        this.source = source;
        this.reason = reason;
    }

    public static Reading measured(String metric, double value, String unit, String source) {
        if (source == null || source.isBlank()) throw new IllegalArgumentException("a measured value must name its source: " + metric);
        if (Double.isNaN(value) || Double.isInfinite(value)) throw new IllegalArgumentException("not a real number: " + metric);
        return new Reading(metric, true, value, null, unit, source, "");
    }

    public static Reading measuredText(String metric, String text, String source) {
        if (source == null || source.isBlank()) throw new IllegalArgumentException("a measured value must name its source: " + metric);
        if (text == null || text.isBlank()) throw new IllegalArgumentException("empty text is not a measurement: " + metric);
        return new Reading(metric, true, 0, text, "", source, "");
    }

    public static Reading missing(String metric, String unit, String reason) {
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("an absent value must give the reason: " + metric);
        return new Reading(metric, false, 0, null, unit, "", reason);
    }

    /** The line the page and the overlay print. Never invents a figure. */
    public String display() {
        if (!measured) return reason;
        if (text != null) return text;
        if (unit == null || unit.isEmpty()) return trim(value);
        if (unit.startsWith("B")) return humanBytes(value, unit);
        return trim(value) + " " + unit;
    }

    /** Bytes and byte rates are shown in the unit a person reads, never as a nine-digit number. */
    private static String humanBytes(double v, String unit) {
        String per = unit.endsWith("/s") ? "/s" : "";
        double scale = 1;
        String suffix = "B";
        if (v >= 1024L * 1024 * 1024) { scale = 1024L * 1024 * 1024; suffix = "GB"; }
        else if (v >= 1024L * 1024) { scale = 1024L * 1024; suffix = "MB"; }
        else if (v >= 1024) { scale = 1024; suffix = "KB"; }
        double shown = v / scale;
        String num = shown >= 100 || Math.abs(shown - Math.rint(shown)) < 0.05
                ? String.valueOf((long) Math.rint(shown))
                : String.format(java.util.Locale.ROOT, "%.1f", shown);
        return num + " " + suffix + per;
    }

    private static String trim(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.05) return String.valueOf((long) Math.rint(v));
        return String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    @Override public String toString() {
        return metric + " = " + (measured ? display() + "  [" + source + "]" : "not measured: " + reason);
    }
}
