package com.dsx.hwmon;

import com.dsx.sensors.Metric;

import java.util.Locale;

/**
 * One alert: a metric, a direction, a threshold, how long it has to stay there, and how often it may speak again.
 *
 * <p>The sustain window is what keeps a single sample from waking the user: a fan that spikes for one sample is not
 * news, and an alert that fires on the spike teaches people to ignore it. The cooldown is the same idea in the other
 * direction, so a metric that sits above its threshold for an hour produces one alert, not one per sample.
 */
public final class AlertRule {

    public enum Direction { ABOVE, BELOW }

    public final String metricId;
    public final Direction direction;
    public final double threshold;
    /** How long the metric must stay past the threshold before the alert is raised. */
    public final long sustainMs;
    /** How long to stay quiet after raising it. */
    public final long cooldownMs;
    public final boolean enabled;

    public AlertRule(String metricId, Direction direction, double threshold, long sustainMs, long cooldownMs, boolean enabled) {
        this.metricId = metricId;
        this.direction = direction;
        this.threshold = threshold;
        this.sustainMs = Math.max(0, sustainMs);
        this.cooldownMs = Math.max(0, cooldownMs);
        this.enabled = enabled;
    }

    public static AlertRule above(String metricId, double threshold) {
        return new AlertRule(metricId, Direction.ABOVE, threshold, 3000, 60_000, true);
    }

    public static AlertRule below(String metricId, double threshold) {
        return new AlertRule(metricId, Direction.BELOW, threshold, 3000, 60_000, true);
    }

    public boolean isPast(double value) {
        return direction == Direction.ABOVE ? value > threshold : value < threshold;
    }

    /** A stable key for the "how long has it been past" bookkeeping. */
    public String key() {
        return metricId + "|" + direction + "|" + threshold;
    }

    /** The sentence the page shows, in the shape the app uses everywhere: what it watches, then what it does. */
    public String describe() {
        Metric m = Metric.describe(metricId);
        String what = m == null ? metricId : com.dsx.i18n.T.t(m.label);
        String unit = m == null || m.unit == null ? "" : m.unit;
        // The words are rows and the numbers are numbers: an alert is a sentence, and Arabic does not put its parts
        // in the same order as English.
        String dir = com.dsx.i18n.T.t(direction == Direction.ABOVE ? "goes above" : "falls below");
        String reading = unit.isEmpty() ? fmt(threshold) : fmt(threshold) + " " + unit;
        String sentence = com.dsx.i18n.T.fmt("{0} {1} {2}", what, dir, reading);
        if (sustainMs > 0) sentence = com.dsx.i18n.T.fmt("{0} for {1} s", sentence, Math.round(sustainMs / 1000.0));
        if (cooldownMs > 0) sentence = com.dsx.i18n.T.fmt("{0}, then stays quiet for {1} s", sentence, Math.round(cooldownMs / 1000.0));
        return sentence;
    }

    private static String fmt(double v) {
        return Math.abs(v - Math.rint(v)) < 0.05 ? String.valueOf((long) Math.rint(v))
                : String.format(Locale.ROOT, "%.1f", v);
    }

    public AlertRule withEnabled(boolean on) {
        return new AlertRule(metricId, direction, threshold, sustainMs, cooldownMs, on);
    }
}
