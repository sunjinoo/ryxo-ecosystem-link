package com.dsx.sensors;

/**
 * One answer for one metric: either a measured value with the place it was read from, or a plain statement that
 * this machine does not expose it and why. There is no third state, no zero standing in for unknown, and no dash
 * that reads like a number.
 *
 * <p>An absent value says which kind of absent it is, because the two mean different things to the person reading
 * the dashboard. {@link State#UNSUPPORTED} means the hardware, the driver or the platform cannot provide this
 * metric at all on this machine, and nothing the user does will change that. {@link State#UNAVAILABLE} means the
 * metric exists on this machine but has no figure at this moment: a rate that needs a second sample, a sensor that
 * a vendor tool is currently holding, a game that is not running. Showing one as the other would send the user
 * looking for a driver for something their hardware never had, or waiting for a figure that will never come.
 */
public final class Reading {

    /** Whether a metric has a figure, cannot have one here, or has none right now. */
    public enum State {
        /** A real number from a named source. */
        MEASURED,
        /** This machine, driver or platform cannot provide it at all. */
        UNSUPPORTED,
        /** It can be provided here, but there is no figure at this moment. */
        UNAVAILABLE
    }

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
    /** Measured, not supported here, or not available right now. */
    public final State state;
    /**
     * What a person can do about this absence, as a translation key, or empty when there is nothing to do.
     *
     * <p>It travels with the reading rather than being looked up from the reason, so the line under the reason cannot
     * drift out of step with the reason above it, and nothing has to compare a translated sentence to a translated
     * sentence to know which absence has a way out. The page translates it; the provider only names it.
     */
    public final String wayOut;

    private Reading(String metric, boolean measured, double value, String text, String unit, String source,
                    String reason, State state, String wayOut) {
        this.metric = metric;
        this.measured = measured;
        this.value = value;
        this.text = text;
        this.unit = unit;
        this.source = source;
        this.reason = reason;
        this.state = state;
        this.wayOut = wayOut == null ? "" : wayOut;
    }

    public static Reading measured(String metric, double value, String unit, String source) {
        if (source == null || source.isBlank()) throw new IllegalArgumentException("a measured value must name its source: " + metric);
        if (Double.isNaN(value) || Double.isInfinite(value)) throw new IllegalArgumentException("not a real number: " + metric);
        return new Reading(metric, true, value, null, unit, source, "", State.MEASURED, "");
    }

    public static Reading measuredText(String metric, String text, String source) {
        if (source == null || source.isBlank()) throw new IllegalArgumentException("a measured value must name its source: " + metric);
        if (text == null || text.isBlank()) throw new IllegalArgumentException("empty text is not a measurement: " + metric);
        return new Reading(metric, true, 0, text, "", source, "", State.MEASURED, "");
    }

    public static Reading missing(String metric, String unit, String reason) {
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("an absent value must give the reason: " + metric);
        return new Reading(metric, false, 0, null, unit, "", reason, State.UNAVAILABLE, "");
    }

    /** An absent value that comes with something the person can do about it. The way out is a key, not a sentence. */
    public static Reading missingWithWayOut(String metric, String unit, String reason, String wayOut) {
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("an absent value must give the reason: " + metric);
        if (wayOut == null || wayOut.isBlank()) throw new IllegalArgumentException("a way out must say what to do: " + metric);
        return new Reading(metric, false, 0, null, unit, "", reason, State.UNAVAILABLE, wayOut);
    }

    /**
     * This machine cannot provide the metric at all: the hardware has no sensor for it, the vendor driver does not
     * publish it, or the platform has no interface to it. The reason says which, so the user is not left guessing
     * whether a driver update would help.
     */
    public static Reading unsupported(String metric, String unit, String reason) {
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("an unsupported metric must give the reason: " + metric);
        return new Reading(metric, false, 0, null, unit, "", reason, State.UNSUPPORTED, "");
    }

    /** The short label the dashboard puts in the state column. */
    public String stateLabel() {
        switch (state) {
            case MEASURED: return "measured";
            case UNSUPPORTED: return "NOT SUPPORTED";
            default: return "UNAVAILABLE";
        }
    }

    /** The line the page and the overlay print. Never invents a figure. */
    public String display() {
        if (!measured) return reason;
        if (text != null) return text;
        if (unit == null || unit.isEmpty()) return trim(value);
        if (unit.startsWith("B")) return humanBytes(value, unit);
        return trim(value) + " " + unit;
    }

    /** The same reading carried to another metric id, for a provider that emits a family of rows. */
    public Reading as(String metricId) {
        return new Reading(metricId, measured, value, text, unit, source, reason, state, wayOut);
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
        return metric + " = " + (measured ? display() + "  [" + source + "]" : stateLabel() + ": " + reason);
    }
}
