package com.dsx.hwmon;

import com.dsx.sensors.Metric;
import com.dsx.sensors.Reading;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Watches the readings against the user's alert rules and says when one is met.
 *
 * <p>Two pieces of state per rule, and both are needed. "Since when has it been past the threshold" turns a single
 * spiky sample into nothing; "when did it last speak" keeps a long excursion to one message. When the metric comes
 * back inside the threshold the first is cleared, so the next excursion has to earn its own sustain window rather
 * than firing on the strength of the last one.
 *
 * <p>Only measured readings are judged. An absent sensor is not a low value, and a rule on GPU temperature must not
 * fire because the GPU driver stopped answering.
 */
public final class AlertEngine {

    /** One rule that was met, with the value that met it. */
    public static final class Fired {
        public final AlertRule rule;
        public final double value;
        public final long at;

        Fired(AlertRule rule, double value, long at) {
            this.rule = rule;
            this.value = value;
            this.at = at;
        }

        /** The line the notification centre and the log carry. */
        public String message() {
            Metric m = Metric.describe(rule.metricId);
            String label = m == null ? rule.metricId : com.dsx.i18n.T.t(m.label);
            String unit = m == null || m.unit == null ? "" : m.unit;
            String shown = Math.abs(value - Math.rint(value)) < 0.05
                    ? String.valueOf((long) Math.rint(value))
                    : String.format(java.util.Locale.ROOT, "%.1f", value);
            return label + " is " + shown + (unit.isEmpty() ? "" : " " + unit);
        }
    }

    private final List<AlertRule> rules = new CopyOnWriteArrayList<>();
    private final Map<String, Long> pastSince = new ConcurrentHashMap<>();
    private final Map<String, Long> lastFired = new ConcurrentHashMap<>();
    private final List<Consumer<Fired>> listeners = new CopyOnWriteArrayList<>();

    public void addListener(Consumer<Fired> c) { listeners.add(c); }

    public List<AlertRule> rules() { return new ArrayList<>(rules); }

    public void setRules(List<AlertRule> next) {
        rules.clear();
        if (next != null) for (AlertRule r : next) if (r != null) rules.add(r);
        pastSince.clear();
    }

    public void addRule(AlertRule r) {
        if (r == null) return;
        rules.add(r);
    }

    public boolean removeRule(AlertRule r) {
        boolean removed = rules.remove(r);
        if (removed) pastSince.remove(r.key());
        return removed;
    }

    public void reset() {
        pastSince.clear();
        lastFired.clear();
    }

    /** Judges one sample. Returns the alerts this sample raised, which is usually none. */
    public List<Fired> evaluate(List<Reading> readings, long now) {
        List<Fired> fired = new ArrayList<>();
        if (readings == null || rules.isEmpty()) return fired;
        for (AlertRule rule : rules()) {
            if (!rule.enabled) continue;
            Reading r = find(readings, rule.metricId);
            if (r == null || !r.measured) {
                // no figure is not a low figure: a rule waits for the sensor to answer again
                pastSince.remove(rule.key());
                continue;
            }
            if (!rule.isPast(r.value)) {
                pastSince.remove(rule.key());
                continue;
            }
            long since = pastSince.computeIfAbsent(rule.key(), k -> now);
            if (now - since < rule.sustainMs) continue;
            Long last = lastFired.get(rule.key());
            if (last != null && rule.cooldownMs > 0 && now - last < rule.cooldownMs) continue;
            lastFired.put(rule.key(), now);
            Fired f = new Fired(rule, r.value, now);
            fired.add(f);
        }
        for (Fired f : fired) {
            for (Consumer<Fired> c : listeners) {
                try {
                    c.accept(f);
                } catch (Exception ignored) {
                    // a listener that throws must not stop the others or the sampler
                }
            }
        }
        return fired;
    }

    private static Reading find(List<Reading> readings, String id) {
        for (Reading r : readings) if (r != null && id.equals(r.metric)) return r;
        return null;
    }
}
